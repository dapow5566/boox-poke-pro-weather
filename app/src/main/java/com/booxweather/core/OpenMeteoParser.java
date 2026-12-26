package com.booxweather.core;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Open-Meteo Forecast 與 Air Quality API URL 建構與 JSON 解析器（免 API Key）。
 */
public final class OpenMeteoParser {

    public static final String FORECAST_BASE_URL = "https://api.open-meteo.com/v1/forecast";
    public static final String AIR_QUALITY_BASE_URL = "https://air-quality-api.open-meteo.com/v1/air-quality";

    private OpenMeteoParser() {}

    public static String buildForecastUrl(LocationConfig loc) {
        String tz = encodeParam(loc.timezone);
        return String.format(
                Locale.US,
                "%s?latitude=%.4f&longitude=%.4f&timezone=%s&forecast_days=6"
                        + "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,wind_speed_10m"
                        + "&hourly=temperature_2m,apparent_temperature,precipitation_probability,precipitation,weather_code"
                        + "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,precipitation_sum,uv_index_max,sunrise,sunset",
                FORECAST_BASE_URL,
                loc.latitude,
                loc.longitude,
                tz
        );
    }

    public static String buildAirQualityUrl(LocationConfig loc) {
        String tz = encodeParam(loc.timezone);
        return String.format(
                Locale.US,
                "%s?latitude=%.4f&longitude=%.4f&timezone=%s&current=us_aqi,pm2_5,pm10",
                AIR_QUALITY_BASE_URL,
                loc.latitude,
                loc.longitude,
                tz
        );
    }

    private static String encodeParam(String value) {
        try {
            return java.net.URLEncoder.encode(value, "UTF-8");
        } catch (Exception e) {
            return value;
        }
    }

    public static WeatherModels.CityWeather parse(
            LocationConfig location,
            String forecastJson,
            String airQualityJson,
            long fetchedAtMillis
    ) throws JSONException {
        JSONObject root = new JSONObject(forecastJson);
        JSONObject current = root.optJSONObject("current");
        if (current == null) {
            throw new JSONException("Forecast JSON 缺少 current 欄位");
        }

        double currentTemp = current.optDouble("temperature_2m", 0.0);
        double apparentTemp = current.optDouble("apparent_temperature", currentTemp);
        int humidity = (int) Math.round(current.optDouble("relative_humidity_2m", 0.0));
        double windSpeed = current.optDouble("wind_speed_10m", 0.0);
        int weatherCode = current.optInt("weather_code", 3);
        boolean isDay = current.optInt("is_day", 1) == 1;
        String currentTimeStr = current.optString("time", "");

        WeatherModels.WmoInfo curWmo = WeatherModels.decodeWmo(weatherCode, isDay);

        // Daily
        JSONObject dailyObj = root.optJSONObject("daily");
        double todayMin = currentTemp;
        double todayMax = currentTemp;
        int todayPrecip = 0;
        double todayPrecipMm = 0.0;
        double uvMax = 0.0;
        String sunrise = "--:--";
        String sunset = "--:--";
        List<WeatherModels.DailyForecast> dailyList = new ArrayList<>();

        if (dailyObj != null) {
            JSONArray times = dailyObj.optJSONArray("time");
            JSONArray mins = dailyObj.optJSONArray("temperature_2m_min");
            JSONArray maxs = dailyObj.optJSONArray("temperature_2m_max");
            JSONArray precs = dailyObj.optJSONArray("precipitation_probability_max");
            JSONArray precipSums = dailyObj.optJSONArray("precipitation_sum");
            JSONArray codes = dailyObj.optJSONArray("weather_code");
            JSONArray uvs = dailyObj.optJSONArray("uv_index_max");
            JSONArray sunrises = dailyObj.optJSONArray("sunrise");
            JSONArray sunsets = dailyObj.optJSONArray("sunset");

            if (times != null && times.length() > 0) {
                todayMin = optDouble(mins, 0, currentTemp);
                todayMax = optDouble(maxs, 0, currentTemp);
                todayPrecip = (int) Math.round(optDouble(precs, 0, 0.0));
                todayPrecipMm = Math.max(0.0, optDouble(precipSums, 0, 0.0));
                uvMax = optDouble(uvs, 0, 0.0);
                sunrise = extractHm(optString(sunrises, 0));
                sunset = extractHm(optString(sunsets, 0));

                // 從明天起取最多 4~5 天預報
                for (int i = 1; i < times.length() && dailyList.size() < 5; i++) {
                    String dateStr = times.optString(i, "");
                    int code = codes != null ? codes.optInt(i, 3) : 3;
                    WeatherModels.WmoInfo dw = WeatherModels.decodeWmo(code, true);
                    dailyList.add(new WeatherModels.DailyForecast(
                            dateStr,
                            weekdayFromIsoDate(dateStr),
                            optDouble(mins, i, todayMin),
                            optDouble(maxs, i, todayMax),
                            (int) Math.round(optDouble(precs, i, 0.0)),
                            Math.max(0.0, optDouble(precipSums, i, 0.0)),
                            code,
                            dw.icon,
                            dw.description
                    ));
                }
            }
        }

        // Hourly (從目前時間起往後取 24 小時，每 3 小時 1 點共 8 點，若不足則依序取)
        List<WeatherModels.HourlyPoint> hourlyList = new ArrayList<>();
        JSONObject hourlyObj = root.optJSONObject("hourly");
        if (hourlyObj != null) {
            JSONArray hTimes = hourlyObj.optJSONArray("time");
            JSONArray hTemps = hourlyObj.optJSONArray("temperature_2m");
            JSONArray hApparentTemps = hourlyObj.optJSONArray("apparent_temperature");
            JSONArray hPrecs = hourlyObj.optJSONArray("precipitation_probability");
            JSONArray hPrecipMms = hourlyObj.optJSONArray("precipitation");
            JSONArray hCodes = hourlyObj.optJSONArray("weather_code");
            if (hTimes != null && hTimes.length() > 0) {
                int startIdx = findHourlyStartIndex(hTimes, currentTimeStr);
                for (int offset = 0; offset < 24 && (startIdx + offset) < hTimes.length(); offset += 3) {
                    int idx = startIdx + offset;
                    String tStr = hTimes.optString(idx, "");
                    String label = extractHourLabel(tStr);
                    int hourOfDay = extractHourInt(tStr);
                    int code = hCodes != null ? hCodes.optInt(idx, 3) : 3;
                    WeatherModels.WmoInfo hw = WeatherModels.decodeWmo(code, hourOfDay >= 6 && hourOfDay < 18);
                    // 取該 3 小時區間 [idx, idx+2] 的最高降雨機率與累計總雨量(mm)
                    double maxWindowPrecip = 0.0;
                    double sumWindowMm = 0.0;
                    int windowEnd = Math.min(hTimes.length(), idx + 3);
                    for (int wIdx = idx; wIdx < windowEnd; wIdx++) {
                        double p = optDouble(hPrecs, wIdx, 0.0);
                        if (p > maxWindowPrecip) {
                            maxWindowPrecip = p;
                        }
                        double mm = optDouble(hPrecipMms, wIdx, 0.0);
                        if (mm > 0.0) {
                            sumWindowMm += mm;
                        }
                    }
                    double apparent = optDoubleNullable(hApparentTemps, idx);
                    hourlyList.add(new WeatherModels.HourlyPoint(
                            label,
                            optDouble(hTemps, idx, currentTemp),
                            apparent,
                            (int) Math.round(maxWindowPrecip),
                            sumWindowMm,
                            code,
                            hw.icon
                    ));
                }
            }
        }

        // Air Quality (容錯：即使空品 API 暫時失敗也不影響主天氣)
        Integer usAqi = null;
        Double pm25 = null;
        if (airQualityJson != null && !airQualityJson.trim().isEmpty()) {
            try {
                JSONObject aqRoot = new JSONObject(airQualityJson);
                JSONObject aqCur = aqRoot.optJSONObject("current");
                if (aqCur != null) {
                    if (!aqCur.isNull("us_aqi")) {
                        usAqi = (int) Math.round(aqCur.optDouble("us_aqi"));
                    }
                    if (!aqCur.isNull("pm2_5")) {
                        pm25 = aqCur.optDouble("pm2_5");
                    }
                }
            } catch (JSONException ignored) {
            }
        }
        String aqiLevel = WeatherModels.classifyAqi(usAqi, pm25);

        return new WeatherModels.CityWeather(
                location.name,
                fetchedAtMillis,
                currentTemp,
                apparentTemp,
                humidity,
                windSpeed,
                weatherCode,
                curWmo.description,
                curWmo.icon,
                isDay,
                todayMin,
                todayMax,
                todayPrecip,
                todayPrecipMm,
                uvMax,
                sunrise,
                sunset,
                usAqi,
                pm25,
                aqiLevel,
                hourlyList,
                dailyList
        );
    }

    private static int findHourlyStartIndex(JSONArray hTimes, String currentTimeStr) {
        if (currentTimeStr == null || currentTimeStr.length() < 13) return 0;
        String hourPrefix = currentTimeStr.substring(0, 13); // "YYYY-MM-DDTHH"
        for (int i = 0; i < hTimes.length(); i++) {
            String item = hTimes.optString(i, "");
            if (item.startsWith(hourPrefix)) {
                return i;
            }
        }
        return 0;
    }

    private static double optDouble(JSONArray arr, int idx, double fallback) {
        if (arr == null || idx < 0 || idx >= arr.length() || arr.isNull(idx)) return fallback;
        double v = arr.optDouble(idx, fallback);
        return Double.isNaN(v) ? fallback : v;
    }

    private static double optDoubleNullable(JSONArray arr, int idx) {
        if (arr == null || idx < 0 || idx >= arr.length() || arr.isNull(idx)) return Double.NaN;
        return arr.optDouble(idx, Double.NaN);
    }

    private static String optString(JSONArray arr, int idx) {
        if (arr == null || idx < 0 || idx >= arr.length() || arr.isNull(idx)) return "";
        return arr.optString(idx, "");
    }

    private static String extractHm(String iso) {
        if (iso == null) return "--:--";
        int t = iso.indexOf('T');
        if (t >= 0 && iso.length() >= t + 6) {
            return iso.substring(t + 1, t + 6);
        }
        return "--:--";
    }

    private static String extractHourLabel(String iso) {
        if (iso == null) return "--";
        int t = iso.indexOf('T');
        if (t >= 0 && iso.length() >= t + 3) {
            return iso.substring(t + 1, t + 3) + "時";
        }
        return "--";
    }

    private static int extractHourInt(String iso) {
        try {
            int t = iso.indexOf('T');
            if (t >= 0 && iso.length() >= t + 3) {
                return Integer.parseInt(iso.substring(t + 1, t + 3));
            }
        } catch (Exception ignored) {
        }
        return 12;
    }

    private static String weekdayFromIsoDate(String dateStr) {
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            sdf.setTimeZone(TimeZone.getTimeZone("Asia/Taipei"));
            Date d = sdf.parse(dateStr);
            if (d != null) {
                Calendar cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Taipei"));
                cal.setTime(d);
                int dow = cal.get(Calendar.DAY_OF_WEEK); // 1=Sun..7=Sat
                return "週" + WeatherModels.WEEKDAY_ZH[dow - 1];
            }
        } catch (ParseException ignored) {
        }
        return dateStr;
    }
}
