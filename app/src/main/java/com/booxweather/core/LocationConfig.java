package com.booxweather.core;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 單一顯示地區之設定（名稱、經緯度、時區、NCDR 警特報關鍵字）。
 */
public final class LocationConfig {
    public final String name;
    public final double latitude;
    public final double longitude;
    public final String timezone;
    public final List<String> alertKeywords;

    public LocationConfig(
            String name,
            double latitude,
            double longitude,
            String timezone,
            List<String> alertKeywords
    ) {
        this.name = (name == null || name.trim().isEmpty()) ? "未命名地點" : name.trim();
        this.latitude = latitude;
        this.longitude = longitude;
        this.timezone = (timezone == null || timezone.trim().isEmpty()) ? "Asia/Taipei" : timezone.trim();
        List<String> cleaned = new ArrayList<>();
        if (alertKeywords != null) {
            for (String kw : alertKeywords) {
                if (kw != null && !kw.trim().isEmpty()) {
                    cleaned.add(kw.trim());
                }
            }
        }
        this.alertKeywords = Collections.unmodifiableList(cleaned);
    }

    public static LocationConfig defaultCityOne() {
        return new LocationConfig(
                "台中市南屯區",
                24.1381,
                120.6423,
                "Asia/Taipei",
                Arrays.asList("臺中市", "台中市", "南屯區")
        );
    }

    public static LocationConfig defaultCityTwo() {
        return new LocationConfig(
                "苗栗縣三義鄉",
                24.4131,
                120.7704,
                "Asia/Taipei",
                Arrays.asList("苗栗縣", "三義鄉")
        );
    }

    public String alertKeywordsCsv() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < alertKeywords.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(alertKeywords.get(i));
        }
        return sb.toString();
    }

    public static List<String> parseKeywordsCsv(String csv) {
        List<String> list = new ArrayList<>();
        if (csv == null) return list;
        String[] parts = csv.split("[,，、;；\\s]+");
        for (String p : parts) {
            String trimmed = p.trim();
            if (!trimmed.isEmpty() && !list.contains(trimmed)) {
                list.add(trimmed);
            }
        }
        return list;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("name", name);
        obj.put("latitude", latitude);
        obj.put("longitude", longitude);
        obj.put("timezone", timezone);
        JSONArray arr = new JSONArray();
        for (String kw : alertKeywords) {
            arr.put(kw);
        }
        obj.put("alert_keywords", arr);
        return obj;
    }

    public static LocationConfig fromJson(JSONObject obj, LocationConfig fallback) {
        if (obj == null) return fallback;
        String name = obj.optString("name", fallback.name);
        double lat = obj.optDouble("latitude", fallback.latitude);
        double lon = obj.optDouble("longitude", fallback.longitude);
        String tz = obj.optString("timezone", fallback.timezone);
        List<String> keywords = new ArrayList<>();
        JSONArray arr = obj.optJSONArray("alert_keywords");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                String kw = arr.optString(i, "").trim();
                if (!kw.isEmpty()) keywords.add(kw);
            }
        } else {
            keywords.addAll(fallback.alertKeywords);
        }
        return new LocationConfig(name, lat, lon, tz, keywords);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof LocationConfig)) return false;
        LocationConfig that = (LocationConfig) o;
        return Double.compare(that.latitude, latitude) == 0
                && Double.compare(that.longitude, longitude) == 0
                && Objects.equals(name, that.name)
                && Objects.equals(timezone, that.timezone)
                && Objects.equals(alertKeywords, that.alertKeywords);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, latitude, longitude, timezone, alertKeywords);
    }
}
