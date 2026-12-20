package com.booxweather.preview;

import com.booxweather.core.DashboardRenderer;
import com.booxweather.core.LunarCalendar;
import com.booxweather.core.WeatherModels;

import java.io.File;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.TimeZone;

/**
 * 輸出 1448×1072 橫式 BOOX Poke Pro 電子紙雙城市看板預覽圖（常態版與警特報版）。
 */
public final class PreviewMain {

    public static void main(String[] args) throws Exception {
        String outDirPath = System.getProperty("preview.output.dir", "dist");
        File outDir = new File(outDirPath);

        Calendar cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Taipei"));
        cal.set(2026, Calendar.DECEMBER, 19, 6, 30, 0);
        long now = cal.getTimeInMillis();

        WeatherModels.CityWeather nantun = buildMockNantun(now);
        WeatherModels.CityWeather sanyi = buildMockSanyi(now);
        WeatherModels.LunarInfo lunar = LunarCalendar.compute(now);

        WeatherModels.DashboardSnapshot normalSnap = new WeatherModels.DashboardSnapshot(
                nantun, sanyi, Collections.<WeatherModels.WeatherAlert>emptyList(),
                lunar, now, "18:30", 84, false, ""
        );
        renderToPng(normalSnap, new File(outDir, "preview_boox_landscape.png"));

        List<WeatherModels.WeatherAlert> alerts = Arrays.asList(
                new WeatherModels.WeatherAlert("苗栗縣山區大雨特報", "大雨特報", "Moderate", "苗栗縣三義鄉", "2026-12-19T23:00:00+08:00"),
                new WeatherModels.WeatherAlert("臺中市沿海強風特報", "強風特報", "Minor", "臺中市", "2026-12-19T22:00:00+08:00")
        );
        WeatherModels.DashboardSnapshot alertSnap = new WeatherModels.DashboardSnapshot(
                nantun, sanyi, alerts, lunar, now, "18:30", 12, false, ""
        );
        renderToPng(alertSnap, new File(outDir, "preview_boox_alerts.png"));
        System.out.println("Preview PNGs written to: " + outDir.getAbsolutePath());
    }

    private static void renderToPng(WeatherModels.DashboardSnapshot snap, File outFile) throws Exception {
        AwtGraphicsSurface surface = new AwtGraphicsSurface(
                DashboardRenderer.DESIGN_WIDTH,
                DashboardRenderer.DESIGN_HEIGHT
        );
        try {
            DashboardRenderer.render(surface, snap);
            surface.savePng(outFile);
        } finally {
            surface.dispose();
        }
    }

    private static WeatherModels.CityWeather buildMockNantun(long now) {
        List<WeatherModels.HourlyPoint> hourly = Arrays.asList(
                new WeatherModels.HourlyPoint("06時", 17.5, 10, 2, "partly_cloudy"),
                new WeatherModels.HourlyPoint("09時", 21.0, 10, 1, "mostly_clear"),
                new WeatherModels.HourlyPoint("12時", 25.5, 15, 0, "clear"),
                new WeatherModels.HourlyPoint("15時", 26.0, 25, 2, "partly_cloudy"),
                new WeatherModels.HourlyPoint("18時", 22.0, 20, 2, "partly_cloudy"),
                new WeatherModels.HourlyPoint("21時", 19.5, 15, 3, "cloudy"),
                new WeatherModels.HourlyPoint("00時", 18.0, 10, 1, "partly_cloudy_night"),
                new WeatherModels.HourlyPoint("03時", 17.0, 10, 0, "clear_night")
        );
        List<WeatherModels.DailyForecast> daily = Arrays.asList(
                new WeatherModels.DailyForecast("2026-12-20", "週日", 16, 25, 20, 2, "partly_cloudy", "多雲時晴"),
                new WeatherModels.DailyForecast("2026-12-21", "週一", 15, 24, 30, 3, "cloudy", "陰天"),
                new WeatherModels.DailyForecast("2026-12-22", "週二", 14, 21, 70, 61, "rain", "小雨"),
                new WeatherModels.DailyForecast("2026-12-23", "週三", 15, 23, 15, 0, "clear", "晴朗")
        );
        return new WeatherModels.CityWeather(
                "台中市南屯區", now, 22.8, 23.5, 66, 8.4, 2, "多雲時晴", "partly_cloudy", true,
                17.0, 26.0, 25, 5.6, "06:34", "17:15", 46, 11.4, "良好", hourly, daily
        );
    }

    private static WeatherModels.CityWeather buildMockSanyi(long now) {
        List<WeatherModels.HourlyPoint> hourly = Arrays.asList(
                new WeatherModels.HourlyPoint("06時", 14.5, 40, 45, "fog"),
                new WeatherModels.HourlyPoint("09時", 17.0, 45, 3, "cloudy"),
                new WeatherModels.HourlyPoint("12時", 20.5, 55, 80, "rain"),
                new WeatherModels.HourlyPoint("15時", 19.5, 70, 63, "rain"),
                new WeatherModels.HourlyPoint("18時", 17.0, 65, 61, "rain"),
                new WeatherModels.HourlyPoint("21時", 15.5, 50, 51, "drizzle"),
                new WeatherModels.HourlyPoint("00時", 14.5, 40, 45, "fog"),
                new WeatherModels.HourlyPoint("03時", 14.0, 35, 3, "cloudy")
        );
        List<WeatherModels.DailyForecast> daily = Arrays.asList(
                new WeatherModels.DailyForecast("2026-12-20", "週日", 13, 20, 60, 80, "rain", "短暫陣雨"),
                new WeatherModels.DailyForecast("2026-12-21", "週一", 13, 19, 50, 45, "fog", "有霧"),
                new WeatherModels.DailyForecast("2026-12-22", "週二", 12, 17, 85, 65, "heavy_rain", "大雨"),
                new WeatherModels.DailyForecast("2026-12-23", "週三", 13, 20, 25, 2, "partly_cloudy", "多雲時晴")
        );
        return new WeatherModels.CityWeather(
                "苗栗縣三義鄉", now, 18.6, 17.8, 86, 14.2, 80, "短暫陣雨", "rain", true,
                14.0, 21.0, 70, 3.2, "06:35", "17:14", 29, 7.1, "良好", hourly, daily
        );
    }
}
