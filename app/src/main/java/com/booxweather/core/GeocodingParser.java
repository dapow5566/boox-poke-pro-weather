package com.booxweather.core;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 解析 Open-Meteo Geocoding API 回傳之地名搜尋結果，供 App 設定頁線上更換任意地點。
 */
public final class GeocodingParser {

    private GeocodingParser() {}

    public static final class Candidate {
        public final String displayName;
        public final String detailLabel;
        public final LocationConfig locationConfig;

        public Candidate(String displayName, String detailLabel, LocationConfig locationConfig) {
            this.displayName = displayName;
            this.detailLabel = detailLabel;
            this.locationConfig = locationConfig;
        }
    }

    public static List<Candidate> parseSearchResponse(String jsonText) {
        List<Candidate> results = new ArrayList<>();
        if (jsonText == null || jsonText.trim().isEmpty()) {
            return results;
        }
        try {
            JSONObject root = new JSONObject(jsonText);
            JSONArray arr = root.optJSONArray("results");
            if (arr == null) return results;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject item = arr.optJSONObject(i);
                if (item == null) continue;
                String name = item.optString("name", "").trim();
                if (name.isEmpty()) continue;
                double lat = item.optDouble("latitude", Double.NaN);
                double lon = item.optDouble("longitude", Double.NaN);
                if (Double.isNaN(lat) || Double.isNaN(lon)) continue;

                String countryCode = item.optString("country_code", "").trim();
                String country = item.optString("country", "").trim();
                String admin1 = item.optString("admin1", "").trim();
                String admin2 = item.optString("admin2", "").trim();
                String timezone = item.optString("timezone", "Asia/Taipei").trim();
                if (timezone.isEmpty()) timezone = "Asia/Taipei";

                String displayName = buildDisplayName(countryCode, admin1, admin2, name);
                String detail = buildDetailLabel(country, admin1, admin2, lat, lon);
                List<String> keywords = deriveTaiwanAlertKeywords(countryCode, admin1, admin2, name);

                LocationConfig cfg = new LocationConfig(displayName, lat, lon, timezone, keywords);
                results.add(new Candidate(displayName, detail, cfg));
            }
        } catch (JSONException ignored) {
        }
        return results;
    }

    static String buildDisplayName(String countryCode, String admin1, String admin2, String name) {
        if ("TW".equalsIgnoreCase(countryCode)) {
            String county = normalizeTaiwanCounty(admin2.isEmpty() ? admin1 : admin2);
            if (!county.isEmpty() && !name.contains(county) && !county.contains(name)) {
                return county + name;
            }
            return name;
        }
        if (!admin1.isEmpty() && !admin1.equalsIgnoreCase(name)) {
            return name + " · " + admin1;
        }
        return name;
    }

    private static String buildDetailLabel(String country, String admin1, String admin2, double lat, double lon) {
        StringBuilder sb = new StringBuilder();
        if (!country.isEmpty()) sb.append(country);
        if (!admin1.isEmpty()) {
            if (sb.length() > 0) sb.append(" / ");
            sb.append(admin1);
        }
        if (!admin2.isEmpty() && !admin2.equals(admin1)) {
            if (sb.length() > 0) sb.append(" / ");
            sb.append(admin2);
        }
        if (sb.length() > 0) sb.append("  ");
        sb.append(String.format(java.util.Locale.US, "(%.4f, %.4f)", lat, lon));
        return sb.toString();
    }

    static List<String> deriveTaiwanAlertKeywords(String countryCode, String admin1, String admin2, String name) {
        if (!"TW".equalsIgnoreCase(countryCode)) {
            return new ArrayList<>();
        }
        List<String> kws = new ArrayList<>();
        for (String raw : Arrays.asList(normalizeTaiwanCounty(admin1), normalizeTaiwanCounty(admin2), name)) {
            if (raw != null && !raw.trim().isEmpty()) {
                String clean = raw.trim();
                if (!kws.contains(clean)) kws.add(clean);
                String trad = clean.replace("台", "臺");
                if (!kws.contains(trad)) kws.add(trad);
                String simp = clean.replace("臺", "台");
                if (!kws.contains(simp)) kws.add(simp);
            }
        }
        return kws;
    }

    private static String normalizeTaiwanCounty(String raw) {
        if (raw == null) return "";
        String t = raw.trim();
        if (t.isEmpty() || "Taiwan".equalsIgnoreCase(t) || "台灣".equals(t) || "臺灣".equals(t)) {
            return "";
        }
        return t;
    }
}
