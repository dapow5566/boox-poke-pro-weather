package com.booxweather.ui;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;

import com.booxweather.core.DashboardRenderer;
import com.booxweather.core.DrawSurface;
import com.booxweather.core.WeatherModels;

/**
 * 以 Android Canvas 實作 DrawSurface，輸出 1448×1072 高對比電子紙 Bitmap。
 */
public final class AndroidCanvasSurface implements DrawSurface {

    private final Bitmap bitmap;
    private final Canvas canvas;
    private final Paint fillPaint;
    private final Paint strokePaint;
    private final Paint textPaint;

    public AndroidCanvasSurface(int width, int height) {
        this.bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        this.canvas = new Canvas(bitmap);

        this.fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        this.fillPaint.setStyle(Paint.Style.FILL);

        this.strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        this.strokePaint.setStyle(Paint.Style.STROKE);
        this.strokePaint.setStrokeCap(Paint.Cap.ROUND);
        this.strokePaint.setStrokeJoin(Paint.Join.ROUND);

        this.textPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        this.textPaint.setStyle(Paint.Style.FILL);
    }

    public static Bitmap renderToBitmap(WeatherModels.DashboardSnapshot snapshot) {
        AndroidCanvasSurface surface = new AndroidCanvasSurface(
                DashboardRenderer.DESIGN_WIDTH,
                DashboardRenderer.DESIGN_HEIGHT
        );
        DashboardRenderer.render(surface, snapshot);
        return surface.getBitmap();
    }

    public Bitmap getBitmap() {
        return bitmap;
    }

    @Override
    public int getWidth() {
        return bitmap.getWidth();
    }

    @Override
    public int getHeight() {
        return bitmap.getHeight();
    }

    @Override
    public void fillRect(float x, float y, float w, float h, int color) {
        fillPaint.setColor(color);
        canvas.drawRect(x, y, x + w, y + h, fillPaint);
    }

    @Override
    public void strokeRect(float x, float y, float w, float h, float strokeWidth, int color) {
        strokePaint.setColor(color);
        strokePaint.setStrokeWidth(strokeWidth);
        canvas.drawRect(x, y, x + w, y + h, strokePaint);
    }

    @Override
    public void fillRoundRect(float x, float y, float w, float h, float radius, int color) {
        fillPaint.setColor(color);
        canvas.drawRoundRect(new RectF(x, y, x + w, y + h), radius, radius, fillPaint);
    }

    @Override
    public void strokeRoundRect(float x, float y, float w, float h, float radius, float strokeWidth, int color) {
        strokePaint.setColor(color);
        strokePaint.setStrokeWidth(strokeWidth);
        canvas.drawRoundRect(new RectF(x, y, x + w, y + h), radius, radius, strokePaint);
    }

    @Override
    public void drawLine(float x1, float y1, float x2, float y2, float strokeWidth, int color) {
        strokePaint.setColor(color);
        strokePaint.setStrokeWidth(strokeWidth);
        canvas.drawLine(x1, y1, x2, y2, strokePaint);
    }

    @Override
    public void fillCircle(float cx, float cy, float radius, int color) {
        fillPaint.setColor(color);
        canvas.drawCircle(cx, cy, radius, fillPaint);
    }

    @Override
    public void strokeCircle(float cx, float cy, float radius, float strokeWidth, int color) {
        strokePaint.setColor(color);
        strokePaint.setStrokeWidth(strokeWidth);
        canvas.drawCircle(cx, cy, radius, strokePaint);
    }

    @Override
    public void drawArc(float cx, float cy, float radius, float startDeg, float sweepDeg, float strokeWidth, int color) {
        strokePaint.setColor(color);
        strokePaint.setStrokeWidth(strokeWidth);
        canvas.drawArc(new RectF(cx - radius, cy - radius, cx + radius, cy + radius), startDeg, sweepDeg, false, strokePaint);
    }

    @Override
    public void fillPolygon(float[] xs, float[] ys, int color) {
        if (xs == null || ys == null || xs.length < 3) return;
        fillPaint.setColor(color);
        canvas.drawPath(buildPath(xs, ys), fillPaint);
    }

    @Override
    public void strokePolygon(float[] xs, float[] ys, float strokeWidth, int color) {
        if (xs == null || ys == null || xs.length < 3) return;
        strokePaint.setColor(color);
        strokePaint.setStrokeWidth(strokeWidth);
        canvas.drawPath(buildPath(xs, ys), strokePaint);
    }

    private Path buildPath(float[] xs, float[] ys) {
        Path p = new Path();
        p.moveTo(xs[0], ys[0]);
        for (int i = 1; i < xs.length; i++) {
            p.lineTo(xs[i], ys[i]);
        }
        p.close();
        return p;
    }

    private void configureText(float textSizePx, boolean bold) {
        textPaint.setTextSize(textSizePx);
        textPaint.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    }

    @Override
    public float measureText(String text, float textSizePx, boolean bold) {
        if (text == null || text.isEmpty()) return 0f;
        configureText(textSizePx, bold);
        return textPaint.measureText(text);
    }

    @Override
    public void drawTextTop(String text, float x, float topY, float textSizePx, boolean bold, int color, Align align) {
        if (text == null || text.isEmpty()) return;
        configureText(textSizePx, bold);
        textPaint.setColor(color);
        if (align == Align.CENTER) {
            textPaint.setTextAlign(Paint.Align.CENTER);
        } else if (align == Align.RIGHT) {
            textPaint.setTextAlign(Paint.Align.RIGHT);
        } else {
            textPaint.setTextAlign(Paint.Align.LEFT);
        }
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float baseline = topY - fm.ascent;
        canvas.drawText(text, x, baseline, textPaint);
    }
}
