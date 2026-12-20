package com.booxweather.core;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.List;

/**
 * 專為 Android 6.0 (API 23) 相容性設計的 PEM 憑證束逐張解析器：
 * 跳過檔頭註解文字，並逐一解析每個 BEGIN/END CERTIFICATE 區塊，
 * 避免單張現代演算法（如 Ed25519）憑證導致整個 cacert.pem 載入中斷。
 */
public final class PemCertLoader {

    private static final String BEGIN_MARKER = "-----BEGIN CERTIFICATE-----";
    private static final String END_MARKER = "-----END CERTIFICATE-----";

    private PemCertLoader() {}

    public static List<X509Certificate> loadCertificates(InputStream pemStream) throws IOException {
        List<X509Certificate> result = new ArrayList<>();
        CertificateFactory cf;
        try {
            cf = CertificateFactory.getInstance("X.509");
        } catch (Exception e) {
            throw new IOException("無法初始化 X.509 CertificateFactory", e);
        }

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(pemStream, StandardCharsets.UTF_8))) {
            StringBuilder currentBlock = null;
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (BEGIN_MARKER.equals(trimmed)) {
                    currentBlock = new StringBuilder();
                    currentBlock.append(BEGIN_MARKER).append('\n');
                } else if (currentBlock != null) {
                    currentBlock.append(trimmed).append('\n');
                    if (END_MARKER.equals(trimmed)) {
                        try {
                            byte[] bytes = currentBlock.toString().getBytes(StandardCharsets.UTF_8);
                            X509Certificate cert = (X509Certificate) cf.generateCertificate(new ByteArrayInputStream(bytes));
                            if (cert != null) {
                                result.add(cert);
                            }
                        } catch (Exception ignored) {
                            // 忽略 Android 6.0 不支援之單一現代演算法憑證（如 Ed25519），繼續載入其餘 RSA/ECDSA 憑證
                        }
                        currentBlock = null;
                    }
                }
            }
        }
        return result;
    }
}
