package com.booxweather.preview;

import com.booxweather.core.DrawSurface;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

import javax.imageio.ImageIO;

/**
 * 桌面 JVM AWT 繪圖實作，與 Android Canvas 共用同一套 DashboardRenderer 輸出 1448×1072 PNG 預覽圖。
 */
public final class AwtGraphicsSurface implements DrawSurface {

    private final BufferedImage image;
    private final Graphics2D g;
    private final String fontFamily;

    public AwtGraphicsSurface(int width, int height) {
        this.image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        this.g = image.createGraphics();
        this.g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        this.g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        this.g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        this.fontFamily = detectCjkFontFamily();
    }

    private static String detectCjkFontFamily() {
        String[] preferred = {
                "Microsoft JhengHei",
                "Microsoft JhengHei UI",
                "Noto Sans CJK TC",
                "Noto Sans TC",
                "PingFang TC",
                "SansSerif"
        };
        java.awt.GraphicsEnvironment ge = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment();
        String[] available = ge.getAvailableFontFamilyNames();
        for (String want : preferred) {
            for (String a : available) {
                if (a.equalsIgnoreCase(want)) return a;
            }
        }
        return Font.SANS_SERIF;
    }

    public void savePng(File outFile) throws IOException {
        File parent = outFile.getParentFile();
        if (parent != null && !parent.exists()) {
            //noinspection ResultOfMethodCallIgnored
            parent.mkdirs();
        }
        ImageIO.write(image, "png", outFile);
    }

    public void dispose() {
        g.dispose();
    }

    private Color toAwtColor(int argb) {
        return new Color(argb, true);
    }

    @Override
    public int getWidth() {
        return image.getWidth();
    }

    @Override
    public int getHeight() {
        return image.getHeight();
    }

    @Override
    public void fillRect(float x, float y, float w, float h, int color) {
        g.setColor(toAwtColor(color));
        g.fill(new Rectangle2D.Float(x, y, w, h));
    }

    @Override
    public void strokeRect(float x, float y, float w, float h, float strokeWidth, int color) {
        g.setColor(toAwtColor(color));
        g.setStroke(new BasicStroke(strokeWidth));
        g.draw(new Rectangle2D.Float(x, y, w, h));
    }

    @Override
    public void fillRoundRect(float x, float y, float w, float h, float radius, int color) {
        g.setColor(toAwtColor(color));
        g.fill(new RoundRectangle2D.Float(x, y, w, h, radius * 2f, radius * 2f));
    }

    @Override
    public void strokeRoundRect(float x, float y, float w, float h, float radius, float strokeWidth, int color) {
        g.setColor(toAwtColor(color));
        g.setStroke(new BasicStroke(strokeWidth));
        g.draw(new RoundRectangle2D.Float(x, y, w, h, radius * 2f, radius * 2f));
    }

    @Override
    public void drawLine(float x1, float y1, float x2, float y2, float strokeWidth, int color) {
        g.setColor(toAwtColor(color));
        g.setStroke(new BasicStroke(strokeWidth, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Float(x1, y1, x2, y2));
    }

    @Override
    public void fillCircle(float cx, float cy, float radius, int color) {
        g.setColor(toAwtColor(color));
        g.fill(new Ellipse2D.Float(cx - radius, cy - radius, radius * 2f, radius * 2f));
    }

    @Override
    public void strokeCircle(float cx, float cy, float radius, float strokeWidth, int color) {
        g.setColor(toAwtColor(color));
        g.setStroke(new BasicStroke(strokeWidth));
        g.draw(new Ellipse2D.Float(cx - radius, cy - radius, radius * 2f, radius * 2f));
    }

    @Override
    public void drawArc(float cx, float cy, float radius, float startDeg, float sweepDeg, float strokeWidth, int color) {
        g.setColor(toAwtColor(color));
        g.setStroke(new BasicStroke(strokeWidth, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Arc2D.Float(cx - radius, cy - radius, radius * 2f, radius * 2f, -startDeg, -sweepDeg, Arc2D.OPEN));
    }

    @Override
    public void fillPolygon(float[] xs, float[] ys, int color) {
        if (xs == null || ys == null || xs.length < 3) return;
        g.setColor(toAwtColor(color));
        g.fill(buildPath(xs, ys));
    }

    @Override
    public void strokePolygon(float[] xs, float[] ys, float strokeWidth, int color) {
        if (xs == null || ys == null || xs.length < 3) return;
        g.setColor(toAwtColor(color));
        g.setStroke(new BasicStroke(strokeWidth));
        g.draw(buildPath(xs, ys));
    }

    private Path2D buildPath(float[] xs, float[] ys) {
        Path2D.Float p = new Path2D.Float();
        p.moveTo(xs[0], ys[0]);
        for (int i = 1; i < xs.length; i++) {
            p.lineTo(xs[i], ys[i]);
        }
        p.closePath();
        return p;
    }

    private Font makeFont(float sizePx, boolean bold) {
        return new Font(fontFamily, bold ? Font.BOLD : Font.PLAIN, Math.max(8, Math.round(sizePx)));
    }

    @Override
    public float measureText(String text, float textSizePx, boolean bold) {
        if (text == null || text.isEmpty()) return 0f;
        FontMetrics fm = g.getFontMetrics(makeFont(textSizePx, bold));
        return fm.stringWidth(text);
    }

    @Override
    public void drawTextTop(String text, float x, float topY, float textSizePx, boolean bold, int color, Align align) {
        if (text == null || text.isEmpty()) return;
        Font font = makeFont(textSizePx, bold);
        g.setFont(font);
        g.setColor(toAwtColor(color));
        FontMetrics fm = g.getFontMetrics(font);
        float w = fm.stringWidth(text);
        float drawX = x;
        if (align == Align.CENTER) drawX = x - w / 2f;
        else if (align == Align.RIGHT) drawX = x - w;
        float baseline = topY + fm.getAscent();
        g.drawString(text, drawX, baseline);
    }
}
