package com.booxweather.core;

/**
 * 跨平台繪圖介面（由 Android Canvas 與本機 JVM AWT 測試預覽共同實作）。
 * 顏色使用 ARGB int（例如 0xFF000000 為純黑、0xFFFFFFFF 為純白）。
 */
public interface DrawSurface {

    int BLACK = 0xFF000000;
    int DARK = 0xFF2B2B2B;
    int MID = 0xFF6E6E6E;
    int LIGHT = 0xFFC2C2C2;
    int SOFT_BG = 0xFFF0F0F0;
    int WHITE = 0xFFFFFFFF;

    enum Align {
        LEFT, CENTER, RIGHT
    }

    int getWidth();

    int getHeight();

    void fillRect(float x, float y, float w, float h, int color);

    void strokeRect(float x, float y, float w, float h, float strokeWidth, int color);

    void fillRoundRect(float x, float y, float w, float h, float radius, int color);

    void strokeRoundRect(float x, float y, float w, float h, float radius, float strokeWidth, int color);

    void drawLine(float x1, float y1, float x2, float y2, float strokeWidth, int color);

    void fillCircle(float cx, float cy, float radius, int color);

    void strokeCircle(float cx, float cy, float radius, float strokeWidth, int color);

    void drawArc(float cx, float cy, float radius, float startDeg, float sweepDeg, float strokeWidth, int color);

    void fillPolygon(float[] xs, float[] ys, int color);

    void strokePolygon(float[] xs, float[] ys, float strokeWidth, int color);

    float measureText(String text, float textSizePx, boolean bold);

    /**
     * 以文字頂緣 y（top）定位繪製文字，確保 Android Canvas 與 JVM Graphics2D 垂直排版一致。
     */
    void drawTextTop(String text, float x, float topY, float textSizePx, boolean bold, int color, Align align);

    default String fitText(String text, float maxWidth, float textSizePx, boolean bold) {
        if (text == null || text.isEmpty()) return "";
        if (measureText(text, textSizePx, bold) <= maxWidth) return text;
        String ellipsis = "…";
        int lo = 0;
        int hi = text.length();
        String best = ellipsis;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            String cand = text.substring(0, mid).trim() + ellipsis;
            if (measureText(cand, textSizePx, bold) <= maxWidth) {
                best = cand;
                lo = mid + 1;
            } else {
                hi = mid - 1;
            }
        }
        return best;
    }
}
