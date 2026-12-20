package com.booxweather.core;

/**
 * 專為 300 PPI 黑白灰階電子紙設計的高對比向量圖示繪製器。
 */
public final class WeatherIconPainter {

    private WeatherIconPainter() {}

    public static void drawWeatherIcon(DrawSurface s, String iconKey, float cx, float cy, float size) {
        String key = iconKey == null ? "cloudy" : iconKey;
        switch (key) {
            case "clear":
                drawSun(s, cx, cy, size * 0.24f, size * 0.44f, Math.max(2.5f, size * 0.055f));
                break;
            case "clear_night":
                drawCrescentMoon(s, cx, cy, size * 0.34f);
                break;
            case "mostly_clear":
            case "partly_cloudy":
                drawSun(s, cx - size * 0.16f, cy - size * 0.15f, size * 0.16f, size * 0.30f, Math.max(2.0f, size * 0.045f));
                drawCloud(s, cx + size * 0.08f, cy + size * 0.10f, size * 0.72f, DrawSurface.WHITE);
                break;
            case "partly_cloudy_night":
                drawCrescentMoon(s, cx - size * 0.16f, cy - size * 0.16f, size * 0.22f);
                drawCloud(s, cx + size * 0.08f, cy + size * 0.10f, size * 0.72f, DrawSurface.WHITE);
                break;
            case "cloudy":
                drawCloud(s, cx - size * 0.08f, cy - size * 0.10f, size * 0.62f, DrawSurface.LIGHT);
                drawCloud(s, cx + size * 0.06f, cy + size * 0.08f, size * 0.78f, DrawSurface.WHITE);
                break;
            case "fog":
                drawCloud(s, cx, cy - size * 0.12f, size * 0.72f, DrawSurface.SOFT_BG);
                float lineW = Math.max(2.5f, size * 0.055f);
                for (int i = 0; i < 3; i++) {
                    float ly = cy + size * (0.18f + i * 0.13f);
                    float pad = (i == 1) ? size * 0.32f : size * 0.38f;
                    s.drawLine(cx - pad, ly, cx + pad, ly, lineW, DrawSurface.DARK);
                }
                break;
            case "drizzle":
                drawCloud(s, cx, cy - size * 0.14f, size * 0.74f, DrawSurface.WHITE);
                drawRainDrops(s, cx, cy + size * 0.22f, size, 2, false);
                break;
            case "rain":
                drawCloud(s, cx, cy - size * 0.15f, size * 0.74f, DrawSurface.SOFT_BG);
                drawRainDrops(s, cx, cy + size * 0.22f, size, 3, false);
                break;
            case "heavy_rain":
                drawCloud(s, cx, cy - size * 0.16f, size * 0.76f, DrawSurface.LIGHT);
                drawRainDrops(s, cx, cy + size * 0.20f, size, 4, true);
                break;
            case "thunder":
                drawCloud(s, cx, cy - size * 0.16f, size * 0.76f, DrawSurface.LIGHT);
                drawLightning(s, cx, cy + size * 0.24f, size * 0.42f);
                drawRainDrops(s, cx + size * 0.22f, cy + size * 0.24f, size * 0.85f, 1, false);
                break;
            case "snow":
                drawCloud(s, cx, cy - size * 0.15f, size * 0.74f, DrawSurface.WHITE);
                float r = Math.max(2.5f, size * 0.045f);
                s.fillCircle(cx - size * 0.20f, cy + size * 0.24f, r, DrawSurface.BLACK);
                s.fillCircle(cx, cy + size * 0.32f, r, DrawSurface.BLACK);
                s.fillCircle(cx + size * 0.20f, cy + size * 0.24f, r, DrawSurface.BLACK);
                break;
            default:
                drawCloud(s, cx, cy, size * 0.76f, DrawSurface.WHITE);
                break;
        }
    }

    private static void drawSun(DrawSurface s, float cx, float cy, float rInner, float rOuter, float stroke) {
        s.fillCircle(cx, cy, rInner, DrawSurface.WHITE);
        s.strokeCircle(cx, cy, rInner, stroke, DrawSurface.BLACK);
        float rRayStart = rInner + stroke * 1.4f;
        for (int i = 0; i < 8; i++) {
            double rad = Math.toRadians(i * 45.0);
            float x1 = cx + (float) (Math.cos(rad) * rRayStart);
            float y1 = cy + (float) (Math.sin(rad) * rRayStart);
            float x2 = cx + (float) (Math.cos(rad) * rOuter);
            float y2 = cy + (float) (Math.sin(rad) * rOuter);
            s.drawLine(x1, y1, x2, y2, stroke, DrawSurface.BLACK);
        }
    }

    private static void drawCrescentMoon(DrawSurface s, float cx, float cy, float r) {
        s.fillCircle(cx, cy, r, DrawSurface.BLACK);
        s.fillCircle(cx + r * 0.38f, cy - r * 0.16f, r * 0.84f, DrawSurface.WHITE);
        // 補畫小星星
        float sx = cx + r * 0.65f;
        float sy = cy - r * 0.55f;
        float sr = Math.max(3f, r * 0.22f);
        s.drawLine(sx - sr, sy, sx + sr, sy, 2f, DrawSurface.BLACK);
        s.drawLine(sx, sy - sr, sx, sy + sr, 2f, DrawSurface.BLACK);
    }

    private static void drawCloud(DrawSurface s, float cx, float cy, float width, int fillColor) {
        float h = width * 0.54f;
        float stroke = Math.max(2.5f, width * 0.055f);
        float baseH = h * 0.46f;
        float baseY = cy + h * 0.08f;
        float leftR = h * 0.30f;
        float midR = h * 0.40f;
        float rightR = h * 0.28f;

        // 先畫黑色外輪廓
        s.fillCircle(cx - width * 0.24f, baseY + baseH * 0.05f, leftR + stroke, DrawSurface.BLACK);
        s.fillCircle(cx - width * 0.02f, baseY - h * 0.16f, midR + stroke, DrawSurface.BLACK);
        s.fillCircle(cx + width * 0.24f, baseY + baseH * 0.08f, rightR + stroke, DrawSurface.BLACK);
        s.fillRoundRect(cx - width * 0.46f - stroke * 0.5f, baseY - stroke * 0.4f, width * 0.92f + stroke, baseH + stroke * 1.4f, baseH * 0.55f, DrawSurface.BLACK);

        // 再畫內部填色
        s.fillCircle(cx - width * 0.24f, baseY + baseH * 0.05f, leftR, fillColor);
        s.fillCircle(cx - width * 0.02f, baseY - h * 0.16f, midR, fillColor);
        s.fillCircle(cx + width * 0.24f, baseY + baseH * 0.08f, rightR, fillColor);
        s.fillRoundRect(cx - width * 0.44f, baseY + stroke * 0.2f, width * 0.88f, baseH, baseH * 0.45f, fillColor);
    }

    private static void drawRainDrops(DrawSurface s, float cx, float topY, float size, int count, boolean heavy) {
        float stroke = Math.max(2.5f, size * (heavy ? 0.062f : 0.052f));
        float len = size * (heavy ? 0.25f : 0.20f);
        float dx = size * 0.07f;
        float span = size * 0.46f;
        for (int i = 0; i < count; i++) {
            float x = (count == 1) ? cx : (cx - span * 0.5f + span * i / (count - 1));
            float stagger = (i % 2 == 1) ? size * 0.06f : 0f;
            s.drawLine(x, topY + stagger, x - dx, topY + stagger + len, stroke, DrawSurface.BLACK);
        }
    }

    private static void drawLightning(DrawSurface s, float cx, float cy, float h) {
        float[] xs = {cx + h * 0.08f, cx - h * 0.20f, cx + h * 0.02f, cx - h * 0.14f, cx + h * 0.22f, cx + h * 0.00f};
        float[] ys = {cy - h * 0.45f, cy + h * 0.05f, cy + h * 0.05f, cy + h * 0.52f, cy - h * 0.05f, cy - h * 0.05f};
        s.fillPolygon(xs, ys, DrawSurface.BLACK);
    }

    public static void drawDroplet(DrawSurface s, float cx, float cy, float size, int color) {
        float r = size * 0.34f;
        s.fillCircle(cx, cy + size * 0.16f, r, color);
        float[] xs = {cx, cx - r * 0.96f, cx + r * 0.96f};
        float[] ys = {cy - size * 0.46f, cy + size * 0.12f, cy + size * 0.12f};
        s.fillPolygon(xs, ys, color);
    }

    public static void drawAlertTriangle(DrawSurface s, float cx, float cy, float size, int color, int innerColor) {
        float halfW = size * 0.52f;
        float halfH = size * 0.45f;
        float[] xs = {cx, cx - halfW, cx + halfW};
        float[] ys = {cy - halfH, cy + halfH, cy + halfH};
        s.fillPolygon(xs, ys, color);
        s.drawLine(cx, cy - halfH * 0.35f, cx, cy + halfH * 0.30f, Math.max(2.5f, size * 0.11f), innerColor);
        s.fillCircle(cx, cy + halfH * 0.62f, Math.max(2f, size * 0.07f), innerColor);
    }

    public static void drawMoonPhase(DrawSurface s, float cx, float cy, float radius, double phase) {
        // 先畫黑色底圓，再依月相比例逐列畫出亮部（北半球：0.0=朔全暗, 0.25=右半亮, 0.5=全亮, 0.75=左半亮）
        s.fillCircle(cx, cy, radius, DrawSurface.BLACK);
        int steps = Math.max(12, (int) (radius * 2));
        double k = Math.cos(2.0 * Math.PI * phase); // 1=new, 0=quarter, -1=full
        boolean waxing = phase < 0.5;
        for (int i = -steps; i <= steps; i++) {
            float dy = (i / (float) steps) * radius;
            float halfChord = (float) Math.sqrt(Math.max(0.0, radius * radius - dy * dy));
            float terminatorX = (float) (halfChord * k);
            float xStart;
            float xEnd;
            if (waxing) {
                xStart = cx + terminatorX;
                xEnd = cx + halfChord;
            } else {
                xStart = cx - halfChord;
                xEnd = cx - terminatorX;
            }
            if (xEnd > xStart + 0.3f) {
                s.drawLine(xStart, cy + dy, xEnd, cy + dy, 1.4f, DrawSurface.WHITE);
            }
        }
        s.strokeCircle(cx, cy, radius, 2.0f, DrawSurface.BLACK);
    }

    public static void drawGearIcon(DrawSurface s, float cx, float cy, float radius, int color) {
        float outerR = radius;
        float innerR = radius * 0.68f;
        float holeR = radius * 0.32f;
        float toothW = Math.max(3f, radius * 0.26f);
        for (int i = 0; i < 8; i++) {
            double rad = Math.toRadians(i * 45.0);
            float x1 = cx + (float) (Math.cos(rad) * (innerR * 0.7f));
            float y1 = cy + (float) (Math.sin(rad) * (innerR * 0.7f));
            float x2 = cx + (float) (Math.cos(rad) * outerR);
            float y2 = cy + (float) (Math.sin(rad) * outerR);
            s.drawLine(x1, y1, x2, y2, toothW, color);
        }
        s.fillCircle(cx, cy, innerR, color);
        s.fillCircle(cx, cy, holeR, DrawSurface.WHITE);
    }

    public static void drawBatteryIcon(DrawSurface s, float x, float y, float w, float h, int percent, boolean charging, int fgColor, int bgColor) {
        int clamped = Math.max(0, Math.min(100, percent));
        float tipW = 5f;
        float bodyW = w - tipW;
        s.strokeRoundRect(x, y, bodyW, h, 4f, 2.5f, fgColor);
        s.fillRect(x + bodyW, y + h * 0.28f, tipW, h * 0.44f, fgColor);
        float pad = 4f;
        float fillMaxW = bodyW - pad * 2f;
        float fillW = fillMaxW * (clamped / 100f);
        if (fillW > 1f) {
            s.fillRect(x + pad, y + pad, fillW, h - pad * 2f, fgColor);
        }
        if (charging) {
            // 充電標示：中央小閃電
            drawLightning(s, x + bodyW * 0.5f, y + h * 0.5f, h * 0.8f);
        }
    }
}
