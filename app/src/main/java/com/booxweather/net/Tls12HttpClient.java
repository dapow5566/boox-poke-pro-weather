package com.booxweather.net;

import android.content.Context;

import com.booxweather.R;
import com.booxweather.core.GeocodingParser;
import com.booxweather.core.LocationConfig;
import com.booxweather.core.NcdrAlertParser;
import com.booxweather.core.OpenMeteoParser;
import com.booxweather.core.PemCertLoader;
import com.booxweather.core.WeatherModels;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.Socket;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

/**
 * Android 6.0 (API 23) 專用現代 HTTPS 用戶端：
 * 使用 PemCertLoader 逐張載入最新 Mozilla CA 憑證束（含 ISRG Root X1）並強制啟用 TLS 1.2，
 * 避免舊系統憑證過期或單張 Ed25519 憑證中斷解析的問題。
 */
public final class Tls12HttpClient {

    private static final int CONNECT_TIMEOUT_MS = 12_000;
    private static final int READ_TIMEOUT_MS = 15_000;
    private static final int MAX_RETRIES = 3;

    private static volatile SSLSocketFactory cachedSocketFactory;
    private static volatile int loadedBundledCertCount = 0;
    private static volatile String sslInitError = "";

    private final Context appContext;

    public Tls12HttpClient(Context context) {
        this.appContext = context.getApplicationContext();
    }

    public static String getSslDiagnosticSummary() {
        if (!sslInitError.isEmpty()) {
            return "SSL初始化異常: " + sslInitError;
        }
        return "CA已載入:" + loadedBundledCertCount + "張";
    }

    public String getString(String urlString) throws IOException {
        return getString(urlString, CONNECT_TIMEOUT_MS, READ_TIMEOUT_MS, MAX_RETRIES);
    }

    public String getString(String urlString, int connectTimeoutMs, int readTimeoutMs, int maxRetries) throws IOException {
        IOException lastError = null;
        for (int attempt = 1; attempt <= maxRetries; attempt++) {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(urlString);
                conn = (HttpURLConnection) url.openConnection();
                if (conn instanceof HttpsURLConnection) {
                    SSLSocketFactory factory = getOrCreateSocketFactory();
                    if (factory != null) {
                        ((HttpsURLConnection) conn).setSSLSocketFactory(factory);
                    }
                }
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(connectTimeoutMs);
                conn.setReadTimeout(readTimeoutMs);
                conn.setInstanceFollowRedirects(true);
                conn.setRequestProperty("User-Agent", "BooxWeather/1.0.1 (Android 6.0; E-Ink Dashboard)");
                conn.setRequestProperty("Accept", "application/json, application/xml, text/xml, */*");

                int code = conn.getResponseCode();
                if (code >= 200 && code < 300) {
                    return readStream(conn.getInputStream());
                }
                lastError = new IOException("HTTP " + code);
            } catch (IOException e) {
                lastError = e;
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
            if (attempt < maxRetries) {
                try {
                    Thread.sleep(1000L * attempt);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        throw lastError != null ? lastError : new IOException("未知網路錯誤");
    }

    public List<GeocodingParser.Candidate> searchLocations(String query) throws IOException {
        String encoded = URLEncoder.encode(query.trim(), "UTF-8");
        String url = "https://geocoding-api.open-meteo.com/v1/search?name=" + encoded
                + "&count=10&language=zh&format=json";
        String body = getString(url, 10_000, 12_000, 2);
        return GeocodingParser.parseSearchResponse(body);
    }

    public String[] fetchCityRawJson(LocationConfig loc) throws IOException {
        String forecastJson = getString(OpenMeteoParser.buildForecastUrl(loc));
        String aqiJson = "";
        try {
            aqiJson = getString(OpenMeteoParser.buildAirQualityUrl(loc), 8_000, 10_000, 1);
        } catch (IOException ignored) {
            // 空品 API 失敗時不中斷主天氣顯示
        }
        return new String[]{forecastJson, aqiJson};
    }

    public List<WeatherModels.WeatherAlert> fetchNcdrAlerts(List<String> combinedKeywords, long nowMillis) {
        if (combinedKeywords == null || combinedKeywords.isEmpty()) {
            return new ArrayList<>();
        }
        List<WeatherModels.WeatherAlert> matched = new ArrayList<>();
        long budgetDeadline = System.currentTimeMillis() + 12_000L;
        try {
            String feedJson = getString(NcdrAlertParser.NCDR_JSON_FEED_URL, 6_000, 6_000, 1);
            List<String> capLinks = NcdrAlertParser.extractWeatherCapLinks(feedJson, 8);
            for (String link : capLinks) {
                if (System.currentTimeMillis() > budgetDeadline) break;
                try {
                    String capXml = getString(link, 5_000, 5_000, 1);
                    WeatherModels.WeatherAlert alert = NcdrAlertParser.parseCapXml(capXml, combinedKeywords, nowMillis);
                    if (alert != null) {
                        matched.add(alert);
                    }
                } catch (IOException ignored) {
                }
            }
        } catch (IOException ignored) {
        }
        return NcdrAlertParser.sortAndDeduplicate(matched);
    }

    private String readStream(InputStream in) throws IOException {
        try (InputStream bis = new BufferedInputStream(in);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = bis.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private SSLSocketFactory getOrCreateSocketFactory() {
        if (cachedSocketFactory != null) return cachedSocketFactory;
        synchronized (Tls12HttpClient.class) {
            if (cachedSocketFactory != null) return cachedSocketFactory;
            try {
                X509TrustManager systemTm = createTrustManager(null);
                X509TrustManager bundledTm = createBundledTrustManager();
                X509TrustManager compositeTm = new CompositeTrustManager(bundledTm, systemTm);

                SSLContext sslContext = SSLContext.getInstance("TLSv1.2");
                sslContext.init(null, new TrustManager[]{compositeTm}, null);
                cachedSocketFactory = new Tls12OnlySocketFactory(sslContext.getSocketFactory());
                sslInitError = "";
            } catch (Exception e) {
                sslInitError = e.getClass().getSimpleName() + ": " + e.getMessage();
                return null;
            }
            return cachedSocketFactory;
        }
    }

    private X509TrustManager createBundledTrustManager() throws Exception {
        KeyStore ks = KeyStore.getInstance(KeyStore.getDefaultType());
        ks.load(null, null);
        int idx = 0;
        try (InputStream raw = appContext.getResources().openRawResource(R.raw.cacert)) {
            List<X509Certificate> certs = PemCertLoader.loadCertificates(raw);
            for (X509Certificate cert : certs) {
                try {
                    ks.setCertificateEntry("ca_" + (idx++), cert);
                } catch (Exception ignored) {
                }
            }
        }
        loadedBundledCertCount = idx;
        return createTrustManager(ks);
    }

    private static X509TrustManager createTrustManager(KeyStore ks) throws Exception {
        TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tmf.init(ks);
        for (TrustManager tm : tmf.getTrustManagers()) {
            if (tm instanceof X509TrustManager) {
                return (X509TrustManager) tm;
            }
        }
        throw new IllegalStateException("找不到 X509TrustManager");
    }

    private static final class CompositeTrustManager implements X509TrustManager {
        private final X509TrustManager primary;
        private final X509TrustManager fallback;

        CompositeTrustManager(X509TrustManager primary, X509TrustManager fallback) {
            this.primary = primary;
            this.fallback = fallback;
        }

        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
            try {
                primary.checkClientTrusted(chain, authType);
            } catch (CertificateException e) {
                fallback.checkClientTrusted(chain, authType);
            }
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
            try {
                primary.checkServerTrusted(chain, authType);
            } catch (CertificateException e) {
                fallback.checkServerTrusted(chain, authType);
            }
        }

        @Override
        public X509Certificate[] getAcceptedIssuers() {
            List<X509Certificate> all = new ArrayList<>();
            all.addAll(Arrays.asList(primary.getAcceptedIssuers()));
            all.addAll(Arrays.asList(fallback.getAcceptedIssuers()));
            return all.toArray(new X509Certificate[0]);
        }
    }

    private static final class Tls12OnlySocketFactory extends SSLSocketFactory {
        private final SSLSocketFactory delegate;

        Tls12OnlySocketFactory(SSLSocketFactory delegate) {
            this.delegate = delegate;
        }

        @Override
        public String[] getDefaultCipherSuites() {
            return delegate.getDefaultCipherSuites();
        }

        @Override
        public String[] getSupportedCipherSuites() {
            return delegate.getSupportedCipherSuites();
        }

        @Override
        public Socket createSocket(Socket s, String host, int port, boolean autoClose) throws IOException {
            return enableTls12(delegate.createSocket(s, host, port, autoClose));
        }

        @Override
        public Socket createSocket(String host, int port) throws IOException {
            return enableTls12(delegate.createSocket(host, port));
        }

        @Override
        public Socket createSocket(String host, int port, InetAddress localHost, int localPort) throws IOException {
            return enableTls12(delegate.createSocket(host, port, localHost, localPort));
        }

        @Override
        public Socket createSocket(InetAddress host, int port) throws IOException {
            return enableTls12(delegate.createSocket(host, port));
        }

        @Override
        public Socket createSocket(InetAddress address, int port, InetAddress localAddress, int localPort) throws IOException {
            return enableTls12(delegate.createSocket(address, port, localAddress, localPort));
        }

        private Socket enableTls12(Socket socket) {
            if (socket instanceof SSLSocket) {
                SSLSocket ssl = (SSLSocket) socket;
                List<String> enabled = new ArrayList<>();
                for (String p : ssl.getSupportedProtocols()) {
                    if ("TLSv1.2".equals(p) || "TLSv1.3".equals(p)) {
                        enabled.add(p);
                    }
                }
                if (!enabled.isEmpty()) {
                    ssl.setEnabledProtocols(enabled.toArray(new String[0]));
                }
            }
            return socket;
        }
    }
}
