package com.booxweather.data;

import android.content.Context;

import com.booxweather.core.LocationConfig;
import com.booxweather.core.OpenMeteoParser;
import com.booxweather.core.WeatherModels;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 本機離線快取：保留最近一次成功抓取的兩地氣象與警特報，避免離線時變白畫面。
 */
public final class LocalCacheStore {

    private final File cacheDir;

    public LocalCacheStore(Context context) {
        this.cacheDir = new File(context.getApplicationContext().getFilesDir(), "weather_cache");
        if (!cacheDir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            cacheDir.mkdirs();
        }
    }

    public void saveCityRaw(int slotIndex, String forecastJson, String aqiJson) {
        writeFile("city_" + slotIndex + "_forecast.json", forecastJson);
        writeFile("city_" + slotIndex + "_aqi.json", aqiJson == null ? "" : aqiJson);
    }

    public WeatherModels.CityWeather loadCity(int slotIndex, LocationConfig loc, long fetchedAtMillis) {
        String forecast = readFile("city_" + slotIndex + "_forecast.json");
        if (forecast == null || forecast.isEmpty()) return null;
        String aqi = readFile("city_" + slotIndex + "_aqi.json");
        try {
            return OpenMeteoParser.parse(loc, forecast, aqi, fetchedAtMillis);
        } catch (Exception e) {
            return null;
        }
    }

    public void saveAlerts(List<WeatherModels.WeatherAlert> alerts) {
        try {
            JSONArray arr = new JSONArray();
            if (alerts != null) {
                for (WeatherModels.WeatherAlert a : alerts) {
                    JSONObject obj = new JSONObject();
                    obj.put("title", a.title);
                    obj.put("event", a.event);
                    obj.put("severity", a.severity);
                    obj.put("area", a.area);
                    obj.put("expires", a.expires);
                    arr.put(obj);
                }
            }
            writeFile("alerts.json", arr.toString());
        } catch (Exception ignored) {
        }
    }

    public List<WeatherModels.WeatherAlert> loadAlerts() {
        List<WeatherModels.WeatherAlert> list = new ArrayList<>();
        String raw = readFile("alerts.json");
        if (raw == null || raw.isEmpty()) return list;
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                list.add(new WeatherModels.WeatherAlert(
                        o.optString("title", ""),
                        o.optString("event", ""),
                        o.optString("severity", "Unknown"),
                        o.optString("area", ""),
                        o.optString("expires", "")
                ));
            }
        } catch (Exception ignored) {
        }
        return list;
    }

    private void writeFile(String name, String content) {
        File file = new File(cacheDir, name);
        try (FileOutputStream fos = new FileOutputStream(file)) {
            fos.write(content.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        }
    }

    private String readFile(String name) {
        File file = new File(cacheDir, name);
        if (!file.isFile()) return null;
        try (FileInputStream fis = new FileInputStream(file);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = fis.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }
}
