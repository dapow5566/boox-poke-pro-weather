package com.booxweather.core;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * BOOX Poke Pro 橫式（1448 × 1072）雙城市電子紙天氣看板主繪圖引擎。
 */
public final class DashboardRenderer {

    public static final int DESIGN_WIDTH = 1448;
    public static final int DESIGN_HEIGHT = 1072;

    // 觸控熱區（對應 1448x1072 設計座標）
    public static final float GEAR_BTN_LEFT = 1358f;
    public static final float GEAR_BTN_TOP = 14f;
    public static final float GEAR_BTN_RIGHT = 1434f;
    public static final float GEAR_BTN_BOTTOM = 90f;

    public static final float REFRESH_BTN_LEFT = 920f;
    public static final float REFRESH_BTN_TOP = 14f;
    public static final float REFRESH_BTN_RIGHT = 1230f;
    public static final float REFRESH_BTN_BOTTOM = 90f;

    private static final float MARGIN = 24f;
    private static final float HEADER_BOTTOM = 92f;
    private static final float ADVICE_TOP = 984f;
    private static final float ADVICE_HEIGHT = 68f;

    private static final TimeZone TAIPEI_TZ = TimeZone.getTimeZone("Asia/Taipei");

    private DashboardRenderer() {}

    public static void render(DrawSurface s, WeatherModels.DashboardSnapshot snapshot) {
        final float W = DESIGN_WIDTH;
        final float H = DESIGN_HEIGHT;

        // 純白底色
        s.fillRect(0, 0, W, H, DrawSurface.WHITE);

        // 1. 頂部狀態列
        drawHeaderBar(s, snapshot);

        // 2. 條件式 NCDR 警特報橫幅
        boolean hasAlerts = snapshot.alerts != null && !snapshot.alerts.isEmpty();
        float colsTop = HEADER_BOTTOM + 14f;
        if (hasAlerts) {
            drawAlertBanner(s, snapshot.alerts, MARGIN, HEADER_BOTTOM + 10f, W - MARGIN * 2f, 54f);
            colsTop = HEADER_BOTTOM + 74f;
        }

        // 3. 左右雙欄城市天氣卡片
        float colsBottom = ADVICE_TOP - 14f;
        float colsHeight = colsBottom - colsTop;
        float gap = 24f;
        float colWidth = (W - MARGIN * 2f - gap) / 2f;

        drawCityColumn(s, snapshot.cityOne, MARGIN, colsTop, colWidth, colsHeight, hasAlerts, snapshot.statusNotice);
        // 中央細分隔線
        float midX = W / 2f;
        s.drawLine(midX, colsTop + 6f, midX, colsBottom - 6f, 2f, DrawSurface.LIGHT);
        drawCityColumn(s, snapshot.cityTwo, MARGIN + colWidth + gap, colsTop, colWidth, colsHeight, hasAlerts, snapshot.statusNotice);

        // 4. 底部智慧生活建議列
        drawAdviceBar(s, snapshot);
    }

    private static void drawHeaderBar(DrawSurface s, WeatherModels.DashboardSnapshot snap) {
        long ts = snap.updatedAtMillis > 0 ? snap.updatedAtMillis : System.currentTimeMillis();
        Calendar cal = Calendar.getInstance(TAIPEI_TZ);
        cal.setTimeInMillis(ts);
        String datePart = String.format(
                Locale.US,
                "%04d/%02d/%02d 週%s",
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH),
                WeatherModels.WEEKDAY_ZH[cal.get(Calendar.DAY_OF_WEEK) - 1]
        );

        float curX = MARGIN;
        s.drawTextTop(datePart, curX, 24f, 36f, true, DrawSurface.BLACK, DrawSurface.Align.LEFT);
        curX += s.measureText(datePart, 36f, true) + 22f;

        if (snap.lunarInfo != null) {
            String lunarStr = snap.lunarInfo.lunarDateStr;
            if (snap.lunarInfo.solarTermStr != null && !snap.lunarInfo.solarTermStr.isEmpty()) {
                lunarStr = lunarStr.isEmpty() ? snap.lunarInfo.solarTermStr : (lunarStr + " · " + snap.lunarInfo.solarTermStr);
            }
            if (!lunarStr.isEmpty()) {
                s.drawTextTop(lunarStr, curX, 34f, 24f, false, DrawSurface.DARK, DrawSurface.Align.LEFT);
                curX += s.measureText(lunarStr, 24f, false) + 18f;
            }
            WeatherIconPainter.drawMoonPhase(s, curX + 15f, 50f, 15f, snap.lunarInfo.moonPhase);
            curX += 38f;
            if (snap.lunarInfo.moonPhaseName != null && !snap.lunarInfo.moonPhaseName.isEmpty()) {
                s.drawTextTop(snap.lunarInfo.moonPhaseName, curX, 35f, 22f, false, DrawSurface.MID, DrawSurface.Align.LEFT);
            }
        }

        // 右上角：設定齒輪按鈕
        float gearBoxSize = 56f;
        float gearLeft = DESIGN_WIDTH - MARGIN - gearBoxSize;
        float gearTop = 20f;
        s.strokeRoundRect(gearLeft, gearTop, gearBoxSize, gearBoxSize, 10f, 2f, DrawSurface.BLACK);
        WeatherIconPainter.drawGearIcon(s, gearLeft + gearBoxSize / 2f, gearTop + gearBoxSize / 2f, 17f, DrawSurface.BLACK);

        // 電量徽章（≤15% 反白低電量警示）
        float batRight = gearLeft - 14f;
        boolean lowBat = snap.batteryPercent >= 0 && snap.batteryPercent <= 15 && !snap.isCharging;
        if (snap.batteryPercent >= 0) {
            String batText = snap.batteryPercent + "%";
            float batBoxW = 122f;
            float batBoxH = 44f;
            float batLeft = batRight - batBoxW;
            float batTop = 26f;
            if (lowBat) {
                s.fillRoundRect(batLeft, batTop, batBoxW, batBoxH, 8f, DrawSurface.BLACK);
                WeatherIconPainter.drawBatteryIcon(s, batLeft + 10f, batTop + 11f, 38f, 22f, snap.batteryPercent, false, DrawSurface.WHITE, DrawSurface.BLACK);
                s.drawTextTop(batText, batLeft + 56f, batTop + 8f, 22f, true, DrawSurface.WHITE, DrawSurface.Align.LEFT);
            } else {
                s.strokeRoundRect(batLeft, batTop, batBoxW, batBoxH, 8f, 1.5f, DrawSurface.LIGHT);
                WeatherIconPainter.drawBatteryIcon(s, batLeft + 10f, batTop + 11f, 38f, 22f, snap.batteryPercent, snap.isCharging, DrawSurface.BLACK, DrawSurface.WHITE);
                s.drawTextTop(batText, batLeft + 56f, batTop + 8f, 22f, true, DrawSurface.DARK, DrawSurface.Align.LEFT);
            }
            batRight = batLeft - 16f;
        }

        // 更新時間與下次更新時刻（點擊此區可手動刷新）
        SimpleDateFormat hmFmt = new SimpleDateFormat("HH:mm", Locale.US);
        hmFmt.setTimeZone(TAIPEI_TZ);
        String updatedStr = snap.updatedAtMillis > 0 ? ("更新 " + hmFmt.format(new Date(snap.updatedAtMillis))) : "尚未更新";
        if (snap.statusNotice != null && !snap.statusNotice.isEmpty()) {
            updatedStr = snap.statusNotice;
        }
        String nextStr = "下次 " + snap.nextUpdateLabel + " · 點此更新";
        s.drawTextTop(s.fitText(updatedStr, 310f, 22f, true), batRight, 20f, 22f, true, DrawSurface.BLACK, DrawSurface.Align.RIGHT);
        s.drawTextTop(nextStr, batRight, 50f, 20f, false, DrawSurface.MID, DrawSurface.Align.RIGHT);

        // 頂部底線
        s.drawLine(MARGIN, HEADER_BOTTOM, DESIGN_WIDTH - MARGIN, HEADER_BOTTOM, 2.5f, DrawSurface.BLACK);
    }

    private static void drawAlertBanner(
            DrawSurface s,
            List<WeatherModels.WeatherAlert> alerts,
            float x,
            float y,
            float w,
            float h
    ) {
        s.fillRoundRect(x, y, w, h, 10f, DrawSurface.BLACK);
        WeatherIconPainter.drawAlertTriangle(s, x + 30f, y + h / 2f, 28f, DrawSurface.WHITE, DrawSurface.BLACK);

        StringBuilder sb = new StringBuilder("氣象警特報：");
        for (int i = 0; i < alerts.size() && i < 3; i++) {
            WeatherModels.WeatherAlert a = alerts.get(i);
            if (i > 0) sb.append("  ｜  ");
            String normTitle = a.title == null ? "" : a.title.replace("台", "臺");
            String normArea = a.area == null ? "" : a.area.replace("台", "臺");
            boolean redundantArea = normArea.isEmpty()
                    || normTitle.contains(normArea)
                    || (normArea.length() >= 3 && normTitle.contains(normArea.substring(0, 3)));
            if (!redundantArea) {
                sb.append(a.area).append(" ");
            }
            sb.append(a.title);
        }
        String text = s.fitText(sb.toString(), w - 76f, 24f, true);
        s.drawTextTop(text, x + 56f, y + (h - 28f) / 2f, 24f, true, DrawSurface.WHITE, DrawSurface.Align.LEFT);
    }

    private static void drawCityColumn(
            DrawSurface s,
            WeatherModels.CityWeather city,
            float x,
            float y,
            float w,
            float h,
            boolean compact,
            String statusNotice
    ) {
        // 外框
        s.strokeRoundRect(x, y, w, h, 14f, 2.5f, DrawSurface.BLACK);

        if (city == null) {
            s.drawTextTop("尚未取得天氣資料", x + w / 2f, y + h * 0.38f, 30f, true, DrawSurface.BLACK, DrawSurface.Align.CENTER);
            String detail = (statusNotice != null && !statusNotice.isEmpty())
                    ? statusNotice
                    : "正在透過 Wi-Fi 同步，請稍候或輕點畫面重試";
            drawWrappedCenterText(s, detail, x + 28f, y + h * 0.48f, w - 56f, 20f, 30f, DrawSurface.DARK);
            return;
        }

        // 1. 城市標題列（黑底白字）
        float titleH = 62f;
        s.fillRoundRect(x, y, w, titleH, 14f, DrawSurface.BLACK);
        // 補平底角讓它與下方內容緊密接合
        s.fillRect(x, y + titleH - 14f, w, 14f, DrawSurface.BLACK);

        String cityTitle = s.fitText(city.locationName, w * 0.52f, 31f, true);
        s.drawTextTop(cityTitle, x + 20f, y + 13f, 31f, true, DrawSurface.WHITE, DrawSurface.Align.LEFT);

        String metaRight = String.format(Locale.US, "%s · 日出%s / 日落%s", city.description, city.sunrise, city.sunset);
        s.drawTextTop(s.fitText(metaRight, w * 0.48f, 20f, false), x + w - 18f, y + 20f, 20f, false, DrawSurface.WHITE, DrawSurface.Align.RIGHT);

        float pad = 18f;
        float innerX = x + pad;
        float innerW = w - pad * 2f;
        float curY = y + titleH + (compact ? 12f : 16f);

        // 2. 核心即時區 + 2x2 環境指標
        float heroH = compact ? 182f : 198f;
        drawHeroBlock(s, city, innerX, curY, innerW, heroH);
        curY += heroH + (compact ? 10f : 16f);

        // 分隔線
        s.drawLine(innerX, curY, innerX + innerW, curY, 1.5f, DrawSurface.LIGHT);
        curY += (compact ? 10f : 14f);

        // 3. 未來 24 小時氣溫折線＋降雨長條圖
        float dailyH = compact ? 204f : 218f;
        float chartBottom = y + h - pad - dailyH - (compact ? 14f : 18f);
        float chartH = Math.max(160f, chartBottom - curY);
        drawHourlyChart(s, city.hourly, innerX, curY, innerW, chartH);

        // 4. 未來 4 天預報橫列
        float dailyTop = y + h - pad - dailyH;
        drawDailyForecastRow(s, city.daily, innerX, dailyTop, innerW, dailyH);
    }

    private static void drawHeroBlock(
            DrawSurface s,
            WeatherModels.CityWeather city,
            float x,
            float y,
            float w,
            float h
    ) {
        // 左側：大型向量天氣圖示
        float iconAreaW = 128f;
        WeatherIconPainter.drawWeatherIcon(s, city.icon, x + iconAreaW * 0.48f, y + h * 0.46f, 114f);

        // 中央：超大即時溫度 + 體感 + 今日高低溫
        float tempX = x + iconAreaW + 8f;
        String tempStr = String.format(Locale.US, "%d°", Math.round(city.currentTemp));
        s.drawTextTop(tempStr, tempX, y + 2f, 92f, true, DrawSurface.BLACK, DrawSurface.Align.LEFT);

        String feelsStr = String.format(Locale.US, "體感 %d°", Math.round(city.apparentTemp));
        String rangeStr = String.format(Locale.US, "%d° ~ %d°", Math.round(city.todayMin), Math.round(city.todayMax));
        s.drawTextTop(feelsStr, tempX + 4f, y + 114f, 23f, false, DrawSurface.DARK, DrawSurface.Align.LEFT);
        s.drawTextTop(rangeStr, tempX + 4f, y + 146f, 25f, true, DrawSurface.BLACK, DrawSurface.Align.LEFT);

        // 右側：2x2 環境指標小卡
        float gridX = x + w - 294f;
        float gridW = 294f;
        float cellGap = 10f;
        float cellW = (gridW - cellGap) / 2f;
        float cellH = (h - cellGap) / 2f;

        String precipVal = city.todayPrecipProb + "%";
        String humidVal = city.humidity + "%";
        String uvVal = String.format(Locale.US, "%.0f %s", city.uvIndexMax, WeatherModels.classifyUv(city.uvIndexMax));
        String aqiVal;
        String aqiLabel = "空品 AQI";
        if (city.usAqi != null) {
            aqiVal = city.usAqi + " " + city.aqiLevel;
        } else if (city.pm25 != null) {
            aqiLabel = "PM2.5";
            aqiVal = String.format(Locale.US, "%.0f %s", city.pm25, city.aqiLevel);
        } else {
            aqiVal = "--";
        }

        drawMetricTile(s, gridX, y, cellW, cellH, "今日降雨", precipVal);
        drawMetricTile(s, gridX + cellW + cellGap, y, cellW, cellH, "相對濕度", humidVal);
        drawMetricTile(s, gridX, y + cellH + cellGap, cellW, cellH, "紫外線 UVI", uvVal);
        drawMetricTile(s, gridX + cellW + cellGap, y + cellH + cellGap, cellW, cellH, aqiLabel, aqiVal);
    }

    private static void drawMetricTile(
            DrawSurface s,
            float x,
            float y,
            float w,
            float h,
            String label,
            String value
    ) {
        s.fillRoundRect(x, y, w, h, 8f, DrawSurface.SOFT_BG);
        s.strokeRoundRect(x, y, w, h, 8f, 1.5f, DrawSurface.LIGHT);
        s.drawTextTop(label, x + 12f, y + 10f, 19f, false, DrawSurface.MID, DrawSurface.Align.LEFT);
        String fitVal = s.fitText(value, w - 20f, 26f, true);
        s.drawTextTop(fitVal, x + 12f, y + h - 42f, 26f, true, DrawSurface.BLACK, DrawSurface.Align.LEFT);
    }

    private static void drawHourlyChart(
            DrawSurface s,
            List<WeatherModels.HourlyPoint> hourly,
            float x,
            float y,
            float w,
            float h
    ) {
        s.drawTextTop("未來 24 小時氣溫曲線與降雨機率", x, y, 21f, true, DrawSurface.DARK, DrawSurface.Align.LEFT);

        if (hourly == null || hourly.size() < 2) {
            s.drawTextTop("無逐時預報資料", x + w / 2f, y + h * 0.45f, 22f, false, DrawSurface.MID, DrawSurface.Align.CENTER);
            return;
        }

        int n = Math.min(8, hourly.size());
        float chartTop = y + 34f;
        float labelAxisY = y + h - 26f;
        float rainBottom = labelAxisY - 8f;
        float rainMaxH = Math.max(30f, (rainBottom - chartTop) * 0.27f);
        float tempTop = chartTop + 34f; // 預留溫度數值標籤與折線間距
        float tempBottom = rainBottom - rainMaxH - 18f;

        double minT = Double.MAX_VALUE;
        double maxT = -Double.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            double t = hourly.get(i).temp;
            if (t < minT) minT = t;
            if (t > maxT) maxT = t;
        }
        if (maxT - minT < 3.0) {
            double mid = (maxT + minT) / 2.0;
            minT = mid - 1.5;
            maxT = mid + 1.5;
        }

        // 水平基準虛線
        s.drawLine(x, rainBottom, x + w, rainBottom, 1.5f, DrawSurface.DARK);
        s.drawLine(x, tempBottom + 6f, x + w, tempBottom + 6f, 1f, DrawSurface.LIGHT);

        float padX = 34f;
        float usableW = w - padX * 2f;
        float stepX = usableW / (n - 1);

        float[] px = new float[n];
        float[] py = new float[n];

        for (int i = 0; i < n; i++) {
            WeatherModels.HourlyPoint pt = hourly.get(i);
            px[i] = x + padX + stepX * i;
            double norm = (pt.temp - minT) / (maxT - minT);
            py[i] = tempBottom - (float) (norm * Math.max(24f, tempBottom - tempTop));

            // 降雨機率柱狀條
            float barW = Math.min(34f, stepX * 0.46f);
            float barH = (Math.max(0, Math.min(100, pt.precipProb)) / 100f) * rainMaxH;
            if (barH >= 2f) {
                int barColor = pt.precipProb >= 60 ? DrawSurface.DARK : DrawSurface.LIGHT;
                s.fillRect(px[i] - barW / 2f, rainBottom - barH, barW, barH, barColor);
                s.strokeRect(px[i] - barW / 2f, rainBottom - barH, barW, barH, 1f, DrawSurface.BLACK);
            }
            if (pt.precipProb >= 15) {
                s.drawTextTop(pt.precipProb + "%", px[i], rainBottom - barH - 22f, 16f, false, DrawSurface.DARK, DrawSurface.Align.CENTER);
            }

            // X 軸時間標籤
            s.drawTextTop(pt.timeLabel, px[i], labelAxisY, 18f, false, DrawSurface.DARK, DrawSurface.Align.CENTER);
        }

        // 氣溫折線與資料點
        for (int i = 0; i < n - 1; i++) {
            s.drawLine(px[i], py[i], px[i + 1], py[i + 1], 3.5f, DrawSurface.BLACK);
        }
        for (int i = 0; i < n; i++) {
            s.fillCircle(px[i], py[i], 5.5f, DrawSurface.WHITE);
            s.strokeCircle(px[i], py[i], 5.5f, 3f, DrawSurface.BLACK);
            String tLabel = String.format(Locale.US, "%d°", Math.round(hourly.get(i).temp));
            s.drawTextTop(tLabel, px[i], py[i] - 34f, 20f, true, DrawSurface.BLACK, DrawSurface.Align.CENTER);
        }
    }

    private static void drawDailyForecastRow(
            DrawSurface s,
            List<WeatherModels.DailyForecast> daily,
            float x,
            float y,
            float w,
            float h
    ) {
        int count = Math.min(4, daily == null ? 0 : daily.size());
        if (count == 0) return;

        float gap = 12f;
        float cardW = (w - gap * (count - 1)) / count;

        for (int i = 0; i < count; i++) {
            WeatherModels.DailyForecast d = daily.get(i);
            float cx = x + i * (cardW + gap);
            s.fillRoundRect(cx, y, cardW, h, 10f, DrawSurface.WHITE);
            s.strokeRoundRect(cx, y, cardW, h, 10f, 1.8f, DrawSurface.DARK);

            float center = cx + cardW / 2f;
            s.drawTextTop(d.weekdayLabel, center, y + 12f, 23f, true, DrawSurface.BLACK, DrawSurface.Align.CENTER);

            WeatherIconPainter.drawWeatherIcon(s, d.icon, center, y + 84f, 56f);

            String tempRange = String.format(Locale.US, "%d° / %d°", Math.round(d.tempMax), Math.round(d.tempMin));
            s.drawTextTop(tempRange, center, y + h - 74f, 23f, true, DrawSurface.BLACK, DrawSurface.Align.CENTER);

            // 降雨機率（水滴 + 數值）
            String pStr = d.precipProb + "%";
            float pW = s.measureText(pStr, 20f, false);
            float totalW = 18f + pW;
            float startX = center - totalW / 2f;
            WeatherIconPainter.drawDroplet(s, startX + 7f, y + h - 25f, 18f, d.precipProb >= 50 ? DrawSurface.BLACK : DrawSurface.MID);
            s.drawTextTop(pStr, startX + 18f, y + h - 38f, 20f, false, DrawSurface.DARK, DrawSurface.Align.LEFT);
        }
    }

    private static void drawWrappedCenterText(
            DrawSurface s,
            String text,
            float x,
            float startY,
            float maxWidth,
            float fontSize,
            float lineHeight,
            int color
    ) {
        if (text == null || text.isEmpty()) return;
        float cx = x + maxWidth / 2f;
        StringBuilder line = new StringBuilder();
        float curY = startY;
        int lineCount = 0;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            String cand = line.toString() + ch;
            if (s.measureText(cand, fontSize, false) > maxWidth && line.length() > 0) {
                s.drawTextTop(line.toString(), cx, curY, fontSize, false, color, DrawSurface.Align.CENTER);
                curY += lineHeight;
                line.setLength(0);
                lineCount++;
                if (lineCount >= 5) break;
            }
            line.append(ch);
        }
        if (line.length() > 0 && lineCount < 5) {
            s.drawTextTop(line.toString(), cx, curY, fontSize, false, color, DrawSurface.Align.CENTER);
        }
    }

    private static void drawAdviceBar(DrawSurface s, WeatherModels.DashboardSnapshot snap) {
        float x = MARGIN;
        float y = ADVICE_TOP;
        float w = DESIGN_WIDTH - MARGIN * 2f;
        float h = ADVICE_HEIGHT;

        s.fillRoundRect(x, y, w, h, 12f, DrawSurface.SOFT_BG);
        s.strokeRoundRect(x, y, w, h, 12f, 2f, DrawSurface.BLACK);

        // 左側「建議」黑底膠囊標籤
        float badgeW = 92f;
        float badgeH = 40f;
        s.fillRoundRect(x + 14f, y + (h - badgeH) / 2f, badgeW, badgeH, 8f, DrawSurface.BLACK);
        s.drawTextTop("生活建議", x + 14f + badgeW / 2f, y + (h - 24f) / 2f - 1f, 20f, true, DrawSurface.WHITE, DrawSurface.Align.CENTER);

        String advice = DualCityAdvisor.buildAdvice(snap.cityOne, snap.cityTwo);
        String fit = s.fitText(advice, w - badgeW - 44f, 24f, true);
        s.drawTextTop(fit, x + badgeW + 28f, y + (h - 28f) / 2f - 1f, 24f, true, DrawSurface.BLACK, DrawSurface.Align.LEFT);
    }
}
