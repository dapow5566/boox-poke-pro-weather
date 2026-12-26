package com.booxweather.core;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.TimeZone;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * 驗證 DashboardRenderer 繪製指令不越界、且正確呈現雙城市與警特報文字。
 */
public class DashboardRenderTest {

    private static final class RecordingSurface implements DrawSurface {
        final List<String> drawnTexts = new ArrayList<>();
        int primitiveCount = 0;

        @Override public int getWidth() { return DashboardRenderer.DESIGN_WIDTH; }
        @Override public int getHeight() { return DashboardRenderer.DESIGN_HEIGHT; }
        @Override public void fillRect(float x, float y, float w, float h, int color) { primitiveCount++; }
        @Override public void strokeRect(float x, float y, float w, float h, float sw, int color) { primitiveCount++; }
        @Override public void fillRoundRect(float x, float y, float w, float h, float r, int color) { primitiveCount++; }
        @Override public void strokeRoundRect(float x, float y, float w, float h, float r, float sw, int color) { primitiveCount++; }
        @Override public void drawLine(float x1, float y1, float x2, float y2, float sw, int color) { primitiveCount++; }
        @Override public void fillCircle(float cx, float cy, float r, int color) { primitiveCount++; }
        @Override public void strokeCircle(float cx, float cy, float r, float sw, int color) { primitiveCount++; }
        @Override public void drawArc(float cx, float cy, float r, float s, float swp, float sw, int color) { primitiveCount++; }
        @Override public void fillPolygon(float[] xs, float[] ys, int color) { primitiveCount++; }
        @Override public void strokePolygon(float[] xs, float[] ys, float sw, int color) { primitiveCount++; }
        @Override public float measureText(String text, float sizePx, boolean bold) {
            return text == null ? 0f : text.length() * sizePx * 0.65f;
        }
        @Override public void drawTextTop(String text, float x, float topY, float sizePx, boolean bold, int color, Align align) {
            assertTrue("X 座標越界: " + x, x >= -1f && x <= DashboardRenderer.DESIGN_WIDTH + 1f);
            assertTrue("Y 座標越界: " + topY, topY >= -1f && topY <= DashboardRenderer.DESIGN_HEIGHT + 1f);
            drawnTexts.add(text);
        }
    }

    @Test
    public void testDualCityAndAlertRendering() {
        Calendar cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Taipei"));
        cal.set(2026, Calendar.DECEMBER, 19, 6, 30, 0);
        long now = cal.getTimeInMillis();

        List<WeatherModels.HourlyPoint> hourly = Arrays.asList(
                new WeatherModels.HourlyPoint("06時", 18, 16, 0, 0.0, 2, "partly_cloudy"),
                new WeatherModels.HourlyPoint("09時", 22, 21, 4, 0.3, 1, "mostly_clear"),
                new WeatherModels.HourlyPoint("12時", 25, 27, 10, 0.4, 0, "clear"),
                new WeatherModels.HourlyPoint("15時", 14, 11, 100, 14.2, 65, "heavy_rain")
        );
        List<WeatherModels.DailyForecast> daily = Arrays.asList(
                new WeatherModels.DailyForecast("2026-12-20", "週日", 16, 25, 4, 0.2, 2, "partly_cloudy", "多雲"),
                new WeatherModels.DailyForecast("2026-12-21", "週一", 15, 23, 50, 3.6, 61, "rain", "小雨")
        );
        WeatherModels.CityWeather c1 = new WeatherModels.CityWeather(
                "台中市南屯區", now, 22, 23, 68, 8, 2, "多雲時晴", "partly_cloudy", true,
                17, 26, 25, 1.8, 5.2, "06:34", "17:15", 45, 11.0, "良好", hourly, daily
        );
        WeatherModels.CityWeather c2 = new WeatherModels.CityWeather(
                "苗栗縣三義鄉", now, 18, 17, 85, 12, 61, "小雨", "rain", true,
                14, 21, 70, 37.0, 3.0, "06:35", "17:14", 28, 7.0, "良好", hourly, daily
        );

        RecordingSurface s = new RecordingSurface();
        DashboardRenderer.render(s, new WeatherModels.DashboardSnapshot(
                c1, c2,
                Collections.singletonList(new WeatherModels.WeatherAlert("苗栗縣大雨特報", "大雨特報", "Moderate", "苗栗縣三義鄉", "")),
                LunarCalendar.compute(now), now, "18:30", 12, false, ""
        ));

        assertTrue(s.primitiveCount > 80);
        assertTrue(containsSubstring(s.drawnTexts, "台中市南屯區"));
        assertTrue(containsSubstring(s.drawnTexts, "苗栗縣三義鄉"));
        assertTrue(containsSubstring(s.drawnTexts, "大雨特報"));
        assertTrue(containsSubstring(s.drawnTexts, "12%"));
        // v1.0.9: 體感曲線圖例與線下體感數字（16°、27°、11°）必繪製
        assertTrue(s.drawnTexts.contains("體感"));
        assertTrue(s.drawnTexts.contains("16°"));
        assertTrue(s.drawnTexts.contains("27°"));
        assertTrue(s.drawnTexts.contains("11°"));
        // v1.0.9: ≥10% 與 ≥0.5 純數字雨量必顯示，統一不顯示 mm 單位，且 <10% / <0.5 留白
        assertTrue(s.drawnTexts.contains("10%"));
        assertTrue(s.drawnTexts.contains("50%"));
        assertTrue(s.drawnTexts.contains("100%"));
        assertTrue(s.drawnTexts.contains("14"));
        assertTrue(s.drawnTexts.contains("3.6"));
        assertTrue(s.drawnTexts.contains("1.8"));
        assertTrue(s.drawnTexts.contains("37"));
        assertFalse(containsSubstring(s.drawnTexts, "mm"));
        assertFalse(s.drawnTexts.contains("0%"));
        assertFalse(s.drawnTexts.contains("4%"));
        assertFalse(s.drawnTexts.contains("0.3"));
        assertFalse(s.drawnTexts.contains("0.4"));
        assertFalse(s.drawnTexts.contains("0.2"));
    }

    private boolean containsSubstring(List<String> texts, String sub) {
        for (String t : texts) {
            if (t != null && t.contains(sub)) return true;
        }
        return false;
    }
}
