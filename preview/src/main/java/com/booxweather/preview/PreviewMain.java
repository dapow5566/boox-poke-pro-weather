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
        cal.set(2026, Calendar.DECEMBER, 26, 6, 30, 0);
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
                new WeatherModels.WeatherAlert("苗栗縣山區大雨特報", "大雨特報", "Moderate", "苗栗縣三義鄉", "2026-12-26T23:00:00+08:00"),
                new WeatherModels.WeatherAlert("臺中市沿海強風特報", "強風特報", "Minor", "臺中市", "2026-12-26T22:00:00+08:00")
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
                new WeatherModels.HourlyPoint("06時", 17.5, 16.0, 0, 0.0, 2, "partly_cloudy"),
                new WeatherModels.HourlyPoint("09時", 21.0, 20.0, 4, 0.0, 1, "mostly_clear"),
                new WeatherModels.HourlyPoint("12時", 25.5, 27.0, 10, 0.2, 0, "clear"),
                new WeatherModels.HourlyPoint("15時", 26.0, 27.0, 30, 1.4, 2, "partly_cloudy"),
                new WeatherModels.HourlyPoint("18時", 22.0, 21.0, 20, 0.6, 2, "partly_cloudy"),
                new WeatherModels.HourlyPoint("21時", 19.5, 18.0, 10, 0.0, 3, "cloudy"),
                new WeatherModels.HourlyPoint("00時", 18.0, 16.5, 4, 0.0, 1, "partly_cloudy_night"),
                new WeatherModels.HourlyPoint("03時", 17.0, 15.0, 0, 0.0, 0, "clear_night")
        );
        List<WeatherModels.DailyForecast> daily = Arrays.asList(
                new WeatherModels.DailyForecast("2026-12-27", "週日", 16, 25, 10, 0.2, 2, "partly_cloudy", "多雲時晴"),
                new WeatherModels.DailyForecast("2026-12-28", "週一", 15, 24, 35, 3.2, 3, "cloudy", "陰天"),
                new WeatherModels.DailyForecast("2026-12-29", "週二", 14, 21, 75, 18.0, 61, "rain", "小雨"),
                new WeatherModels.DailyForecast("2026-12-30", "週三", 15, 23, 4, 0.0, 0, "clear", "晴朗")
        );
        return new WeatherModels.CityWeather(
                "台中市南屯區", now, 22.8, 23.5, 66, 8.4, 2, "多雲時晴", "partly_cloudy", true,
                17.0, 26.0, 30, 2.0, 5.6, "06:36", "17:17", 46, 11.4, "良好", hourly, daily
        );
    }

    private static WeatherModels.CityWeather buildMockSanyi(long now) {
        List<WeatherModels.HourlyPoint> hourly = Arrays.asList(
                new WeatherModels.HourlyPoint("06時", 14.5, 12.0, 40, 1.2, 45, "fog"),
                new WeatherModels.HourlyPoint("09時", 17.0, 15.0, 45, 2.5, 3, "cloudy"),
                new WeatherModels.HourlyPoint("12時", 20.5, 18.0, 55, 6.4, 80, "rain"),
                new WeatherModels.HourlyPoint("15時", 19.5, 17.0, 75, 14.0, 63, "rain"),
                new WeatherModels.HourlyPoint("18時", 17.0, 14.0, 65, 8.2, 61, "rain"),
                new WeatherModels.HourlyPoint("21時", 15.5, 13.0, 50, 3.6, 51, "drizzle"),
                new WeatherModels.HourlyPoint("00時", 14.5, 12.0, 35, 0.8, 45, "fog"),
                new WeatherModels.HourlyPoint("03時", 14.0, 11.0, 20, 0.3, 3, "cloudy")
        );
        List<WeatherModels.DailyForecast> daily = Arrays.asList(
                new WeatherModels.DailyForecast("2026-12-27", "週日", 13, 20, 60, 14.0, 80, "rain", "短暫陣雨"),
                new WeatherModels.DailyForecast("2026-12-28", "週一", 13, 19, 45, 5.5, 45, "fog", "有霧"),
                new WeatherModels.DailyForecast("2026-12-29", "週二", 12, 17, 90, 42.0, 65, "heavy_rain", "大雨"),
                new WeatherModels.DailyForecast("2026-12-30", "週三", 13, 20, 20, 0.8, 2, "partly_cloudy", "多雲時晴")
        );
        return new WeatherModels.CityWeather(
                "苗栗縣三義鄉", now, 18.6, 16.2, 86, 14.2, 80, "短暫陣雨", "rain", true,
                14.0, 21.0, 75, 37.0, 3.2, "06:37", "17:16", 29, 7.1, "良好", hourly, daily
        );
    }
}
