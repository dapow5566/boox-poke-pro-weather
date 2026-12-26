package com.booxweather.core;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 天氣、空氣品質、警特報、農曆與看板快照資料模型。
 */
public final class WeatherModels {

    private WeatherModels() {}

    public static final String[] WEEKDAY_ZH = {"日", "一", "二", "三", "四", "五", "六"};

    public static final class WmoInfo {
        public final String description;
        public final String icon;

        public WmoInfo(String description, String icon) {
            this.description = description;
            this.icon = icon;
        }
    }

    private static final Map<Integer, WmoInfo> WMO_MAP = new HashMap<>();

    static {
        WMO_MAP.put(0, new WmoInfo("晴朗", "clear"));
        WMO_MAP.put(1, new WmoInfo("大致晴朗", "mostly_clear"));
        WMO_MAP.put(2, new WmoInfo("多雲時晴", "partly_cloudy"));
        WMO_MAP.put(3, new WmoInfo("陰天", "cloudy"));
        WMO_MAP.put(45, new WmoInfo("有霧", "fog"));
        WMO_MAP.put(48, new WmoInfo("濃霧", "fog"));
        WMO_MAP.put(51, new WmoInfo("微毛毛雨", "drizzle"));
        WMO_MAP.put(53, new WmoInfo("毛毛雨", "drizzle"));
        WMO_MAP.put(55, new WmoInfo("密毛毛雨", "drizzle"));
        WMO_MAP.put(56, new WmoInfo("凍毛毛雨", "drizzle"));
        WMO_MAP.put(57, new WmoInfo("強凍毛毛雨", "drizzle"));
        WMO_MAP.put(61, new WmoInfo("小雨", "rain"));
        WMO_MAP.put(63, new WmoInfo("中雨", "rain"));
        WMO_MAP.put(65, new WmoInfo("大雨", "heavy_rain"));
        WMO_MAP.put(66, new WmoInfo("凍雨", "rain"));
        WMO_MAP.put(67, new WmoInfo("強凍雨", "heavy_rain"));
        WMO_MAP.put(71, new WmoInfo("小雪", "snow"));
        WMO_MAP.put(73, new WmoInfo("中雪", "snow"));
        WMO_MAP.put(75, new WmoInfo("大雪", "snow"));
        WMO_MAP.put(77, new WmoInfo("雪粒", "snow"));
        WMO_MAP.put(80, new WmoInfo("短暫陣雨", "rain"));
        WMO_MAP.put(81, new WmoInfo("陣雨", "rain"));
        WMO_MAP.put(82, new WmoInfo("強陣雨", "heavy_rain"));
        WMO_MAP.put(85, new WmoInfo("陣雪", "snow"));
        WMO_MAP.put(86, new WmoInfo("強陣雪", "snow"));
        WMO_MAP.put(95, new WmoInfo("雷雨", "thunder"));
        WMO_MAP.put(96, new WmoInfo("雷雨冰雹", "thunder"));
        WMO_MAP.put(99, new WmoInfo("強雷雨冰雹", "thunder"));
    }

    public static WmoInfo decodeWmo(int code, boolean isDay) {
        WmoInfo info = WMO_MAP.get(code);
        if (info == null) {
            info = new WmoInfo("多雲", "cloudy");
        }
        if ("clear".equals(info.icon) && !isDay) {
            return new WmoInfo(info.description, "clear_night");
        }
        if ("mostly_clear".equals(info.icon) && !isDay) {
            return new WmoInfo(info.description, "partly_cloudy_night");
        }
        return info;
    }

    public static String classifyAqi(Integer usAqi, Double pm25) {
        if (usAqi != null) {
            if (usAqi <= 50) return "良好";
            if (usAqi <= 100) return "普通";
            if (usAqi <= 150) return "敏感";
            if (usAqi <= 200) return "不健康";
            return "危害";
        }
        if (pm25 != null) {
            if (pm25 <= 15.4) return "良好";
            if (pm25 <= 35.4) return "普通";
            if (pm25 <= 54.4) return "敏感";
            return "不健康";
        }
        return "--";
    }

    public static String classifyUv(double uv) {
        if (uv < 3.0) return "低";
        if (uv < 6.0) return "中";
        if (uv < 8.0) return "高";
        if (uv < 11.0) return "過量";
        return "危險";
    }

    public static final class HourlyPoint {
        public final String timeLabel;
        public final double temp;
        public final double apparentTemp;
        public final int precipProb;
        public final double precipMm;
        public final int weatherCode;
        public final String icon;

        public HourlyPoint(String timeLabel, double temp, int precipProb, int weatherCode, String icon) {
            this(timeLabel, temp, Double.NaN, precipProb, 0.0, weatherCode, icon);
        }

        public HourlyPoint(String timeLabel, double temp, int precipProb, double precipMm, int weatherCode, String icon) {
            this(timeLabel, temp, Double.NaN, precipProb, precipMm, weatherCode, icon);
        }

        public HourlyPoint(
                String timeLabel,
                double temp,
                double apparentTemp,
                int precipProb,
                double precipMm,
                int weatherCode,
                String icon
        ) {
            this.timeLabel = timeLabel;
            this.temp = temp;
            this.apparentTemp = apparentTemp;
            this.precipProb = precipProb;
            this.precipMm = Math.max(0.0, precipMm);
            this.weatherCode = weatherCode;
            this.icon = icon;
        }
    }

    public static final class DailyForecast {
        public final String dateStr;
        public final String weekdayLabel;
        public final double tempMin;
        public final double tempMax;
        public final int precipProb;
        public final double precipSumMm;
        public final int weatherCode;
        public final String icon;
        public final String description;

        public DailyForecast(
                String dateStr,
                String weekdayLabel,
                double tempMin,
                double tempMax,
                int precipProb,
                int weatherCode,
                String icon,
                String description
        ) {
            this(dateStr, weekdayLabel, tempMin, tempMax, precipProb, 0.0, weatherCode, icon, description);
        }

        public DailyForecast(
                String dateStr,
                String weekdayLabel,
                double tempMin,
                double tempMax,
                int precipProb,
                double precipSumMm,
                int weatherCode,
                String icon,
                String description
        ) {
            this.dateStr = dateStr;
            this.weekdayLabel = weekdayLabel;
            this.tempMin = tempMin;
            this.tempMax = tempMax;
            this.precipProb = precipProb;
            this.precipSumMm = Math.max(0.0, precipSumMm);
            this.weatherCode = weatherCode;
            this.icon = icon;
            this.description = description;
        }
    }

    public static final class CityWeather {
        public final String locationName;
        public final long fetchedAtMillis;
        public final double currentTemp;
        public final double apparentTemp;
        public final int humidity;
        public final double windSpeed;
        public final int weatherCode;
        public final String description;
        public final String icon;
        public final boolean isDay;
        public final double todayMin;
        public final double todayMax;
        public final int todayPrecipProb;
        public final double todayPrecipMm;
        public final double uvIndexMax;
        public final String sunrise;
        public final String sunset;
        public final Integer usAqi;
        public final Double pm25;
        public final String aqiLevel;
        public final List<HourlyPoint> hourly;
        public final List<DailyForecast> daily;

        public CityWeather(
                String locationName,
                long fetchedAtMillis,
                double currentTemp,
                double apparentTemp,
                int humidity,
                double windSpeed,
                int weatherCode,
                String description,
                String icon,
                boolean isDay,
                double todayMin,
                double todayMax,
                int todayPrecipProb,
                double uvIndexMax,
                String sunrise,
                String sunset,
                Integer usAqi,
                Double pm25,
                String aqiLevel,
                List<HourlyPoint> hourly,
                List<DailyForecast> daily
        ) {
            this(locationName, fetchedAtMillis, currentTemp, apparentTemp, humidity, windSpeed, weatherCode,
                    description, icon, isDay, todayMin, todayMax, todayPrecipProb, 0.0, uvIndexMax,
                    sunrise, sunset, usAqi, pm25, aqiLevel, hourly, daily);
        }

        public CityWeather(
                String locationName,
                long fetchedAtMillis,
                double currentTemp,
                double apparentTemp,
                int humidity,
                double windSpeed,
                int weatherCode,
                String description,
                String icon,
                boolean isDay,
                double todayMin,
                double todayMax,
                int todayPrecipProb,
                double todayPrecipMm,
                double uvIndexMax,
                String sunrise,
                String sunset,
                Integer usAqi,
                Double pm25,
                String aqiLevel,
                List<HourlyPoint> hourly,
                List<DailyForecast> daily
        ) {
            this.locationName = locationName;
            this.fetchedAtMillis = fetchedAtMillis;
            this.currentTemp = currentTemp;
            this.apparentTemp = apparentTemp;
            this.humidity = humidity;
            this.windSpeed = windSpeed;
            this.weatherCode = weatherCode;
            this.description = description;
            this.icon = icon;
            this.isDay = isDay;
            this.todayMin = todayMin;
            this.todayMax = todayMax;
            this.todayPrecipProb = todayPrecipProb;
            this.todayPrecipMm = Math.max(0.0, todayPrecipMm);
            this.uvIndexMax = uvIndexMax;
            this.sunrise = sunrise == null ? "--:--" : sunrise;
            this.sunset = sunset == null ? "--:--" : sunset;
            this.usAqi = usAqi;
            this.pm25 = pm25;
            this.aqiLevel = aqiLevel == null ? "--" : aqiLevel;
            this.hourly = hourly == null ? Collections.<HourlyPoint>emptyList() : Collections.unmodifiableList(hourly);
            this.daily = daily == null ? Collections.<DailyForecast>emptyList() : Collections.unmodifiableList(daily);
        }
    }

    public static final class WeatherAlert {
        public final String title;
        public final String event;
        public final String severity;
        public final String area;
        public final String expires;

        public WeatherAlert(String title, String event, String severity, String area, String expires) {
            this.title = title;
            this.event = event;
            this.severity = severity;
            this.area = area;
            this.expires = expires;
        }
    }

    public static final class LunarInfo {
        public final String lunarDateStr;
        public final String solarTermStr;
        public final double moonPhase;
        public final String moonPhaseName;

        public LunarInfo(String lunarDateStr, String solarTermStr, double moonPhase, String moonPhaseName) {
            this.lunarDateStr = lunarDateStr;
            this.solarTermStr = solarTermStr;
            this.moonPhase = moonPhase;
            this.moonPhaseName = moonPhaseName;
        }
    }

    public static final class DashboardSnapshot {
        public final CityWeather cityOne;
        public final CityWeather cityTwo;
        public final List<WeatherAlert> alerts;
        public final LunarInfo lunarInfo;
        public final long updatedAtMillis;
        public final String nextUpdateLabel;
        public final int batteryPercent;
        public final boolean isCharging;
        public final String statusNotice; // 例如連線失敗顯示前次資料

        public DashboardSnapshot(
                CityWeather cityOne,
                CityWeather cityTwo,
                List<WeatherAlert> alerts,
                LunarInfo lunarInfo,
                long updatedAtMillis,
                String nextUpdateLabel,
                int batteryPercent,
                boolean isCharging,
                String statusNotice
        ) {
            this.cityOne = cityOne;
            this.cityTwo = cityTwo;
            this.alerts = alerts == null ? Collections.<WeatherAlert>emptyList() : Collections.unmodifiableList(alerts);
            this.lunarInfo = lunarInfo;
            this.updatedAtMillis = updatedAtMillis;
            this.nextUpdateLabel = nextUpdateLabel == null ? "--:--" : nextUpdateLabel;
            this.batteryPercent = batteryPercent;
            this.isCharging = isCharging;
            this.statusNotice = statusNotice == null ? "" : statusNotice;
        }
    }
}
