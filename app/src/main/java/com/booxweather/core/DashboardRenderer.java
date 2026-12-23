package com.booxweather.core;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * BOOX Poke Pro 橫式（1448 × 1072）雙城市電子紙天氣看板主繪圖引擎（v1.0.7 大字高對比視覺化版）。
 */
public final class DashboardRenderer {

    public static final int DESIGN_WIDTH = 1448;
    public static final int DESIGN_HEIGHT = 1072;

    // 觸控熱區（對應 1448x1072 設計座標）
    public static final float GEAR_BTN_LEFT = 1358f;
    public static final float GEAR_BTN_TOP = 12f;
    public static final float GEAR_BTN_RIGHT = 1438f;
    public static final float GEAR_BTN_BOTTOM = 94f;

    public static final float REFRESH_BTN_LEFT = 920f;
    public static final float REFRESH_BTN_TOP = 12f;
    public static final float REFRESH_BTN_RIGHT = 1230f;
    public static final float REFRESH_BTN_BOTTOM = 94f;

    private static final float MARGIN = 18f;
    private static final float HEADER_BOTTOM = 96f;
    private static final float ADVICE_TOP = 982f;
    private static final float ADVICE_HEIGHT = 72f;
    private static final int MIN_DISPLAY_RAIN_PROB = 10;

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
        float colsTop = HEADER_BOTTOM + 12f;
        if (hasAlerts) {
            drawAlertBanner(s, snapshot.alerts, MARGIN, HEADER_BOTTOM + 8f, W - MARGIN * 2f, 56f);
            colsTop = HEADER_BOTTOM + 72f;
        }

        // 3. 左右雙欄城市天氣卡片
        float colsBottom = ADVICE_TOP - 12f;
        float colsHeight = colsBottom - colsTop;
        float gap = 18f;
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
        s.drawTextTop(datePart, curX, 20f, 42f, true, DrawSurface.BLACK, DrawSurface.Align.LEFT);
        curX += s.measureText(datePart, 42f, true) + 20f;

        if (snap.lunarInfo != null) {
            String lunarStr = snap.lunarInfo.lunarDateStr;
            if (snap.lunarInfo.solarTermStr != null && !snap.lunarInfo.solarTermStr.isEmpty()) {
                lunarStr = lunarStr.isEmpty() ? snap.lunarInfo.solarTermStr : (lunarStr + "·" + snap.lunarInfo.solarTermStr);
            }
            if (!lunarStr.isEmpty()) {
                s.drawTextTop(lunarStr, curX, 31f, 27f, true, DrawSurface.DARK, DrawSurface.Align.LEFT);
                curX += s.measureText(lunarStr, 27f, true) + 14f;
            }
            WeatherIconPainter.drawMoonPhase(s, curX + 15f, 50f, 15f, snap.lunarInfo.moonPhase);
            curX += 36f;
            if (snap.lunarInfo.moonPhaseName != null && !snap.lunarInfo.moonPhaseName.isEmpty()) {
                s.drawTextTop(snap.lunarInfo.moonPhaseName, curX, 33f, 25f, false, DrawSurface.DARK, DrawSurface.Align.LEFT);
            }
        }

        // 右上角：設定齒輪按鈕
        float gearBoxSize = 58f;
        float gearLeft = DESIGN_WIDTH - MARGIN - gearBoxSize;
        float gearTop = 18f;
        s.strokeRoundRect(gearLeft, gearTop, gearBoxSize, gearBoxSize, 10f, 2.2f, DrawSurface.BLACK);
        WeatherIconPainter.drawGearIcon(s, gearLeft + gearBoxSize / 2f, gearTop + gearBoxSize / 2f, 18f, DrawSurface.BLACK);

        // 電量徽章（≤15% 反白低電量警示）
        float batRight = gearLeft - 12f;
        boolean lowBat = snap.batteryPercent >= 0 && snap.batteryPercent <= 15 && !snap.isCharging;
        if (snap.batteryPercent >= 0) {
            String batText = snap.batteryPercent + "%";
            float batBoxW = 132f;
            float batBoxH = 48f;
            float batLeft = batRight - batBoxW;
            float batTop = 23f;
            if (lowBat) {
                s.fillRoundRect(batLeft, batTop, batBoxW, batBoxH, 8f, DrawSurface.BLACK);
                WeatherIconPainter.drawBatteryIcon(s, batLeft + 10f, batTop + 12f, 38f, 24f, snap.batteryPercent, false, DrawSurface.WHITE, DrawSurface.BLACK);
                s.drawTextTop(batText, batLeft + 56f, batTop + 7f, 26f, true, DrawSurface.WHITE, DrawSurface.Align.LEFT);
            } else {
                s.strokeRoundRect(batLeft, batTop, batBoxW, batBoxH, 8f, 1.8f, DrawSurface.DARK);
                WeatherIconPainter.drawBatteryIcon(s, batLeft + 10f, batTop + 12f, 38f, 24f, snap.batteryPercent, snap.isCharging, DrawSurface.BLACK, DrawSurface.WHITE);
                s.drawTextTop(batText, batLeft + 56f, batTop + 7f, 26f, true, DrawSurface.BLACK, DrawSurface.Align.LEFT);
            }
            batRight = batLeft - 14f;
        }

        // 更新時間與下次更新時刻（點擊此區可手動刷新）
        SimpleDateFormat hmFmt = new SimpleDateFormat("HH:mm", Locale.US);
        hmFmt.setTimeZone(TAIPEI_TZ);
        String updatedStr = snap.updatedAtMillis > 0 ? ("更新 " + hmFmt.format(new Date(snap.updatedAtMillis))) : "尚未更新";
        if (snap.statusNotice != null && !snap.statusNotice.isEmpty()) {
            updatedStr = snap.statusNotice;
        }
        String nextStr = "下次 " + snap.nextUpdateLabel + " · 點此更新";
        s.drawTextTop(s.fitText(updatedStr, 310f, 26f, true), batRight, 16f, 26f, true, DrawSurface.BLACK, DrawSurface.Align.RIGHT);
        s.drawTextTop(nextStr, batRight, 50f, 22f, false, DrawSurface.DARK, DrawSurface.Align.RIGHT);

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
        WeatherIconPainter.drawAlertTriangle(s, x + 32f, y + h / 2f, 30f, DrawSurface.WHITE, DrawSurface.BLACK);

        StringBuilder sb = new StringBuilder("氣象警特報：");
        for (int i = 0; i < alerts.size() && i < 3; i++) {
            WeatherModels.WeatherAlert a = alerts.get(i);
            if (i > 0) sb.append(" ｜ ");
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
        String text = s.fitText(sb.toString(), w - 76f, 28f, true);
        s.drawTextTop(text, x + 58f, y + (h - 34f) / 2f, 28f, true, DrawSurface.WHITE, DrawSurface.Align.LEFT);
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
            s.drawTextTop("尚未取得天氣資料", x + w / 2f, y + h * 0.38f, 34f, true, DrawSurface.BLACK, DrawSurface.Align.CENTER);
            String detail = (statusNotice != null && !statusNotice.isEmpty())
                    ? statusNotice
                    : "正在透過 Wi-Fi 同步，請稍候或輕點畫面重試";
            drawWrappedCenterText(s, detail, x + 28f, y + h * 0.48f, w - 56f, 24f, 34f, DrawSurface.DARK);
            return;
        }

        // 1. 城市標題列（黑底白字）
        float titleH = 66f;
        s.fillRoundRect(x, y, w, titleH, 14f, DrawSurface.BLACK);
        // 補平底角讓它與下方內容緊密接合
        s.fillRect(x, y + titleH - 14f, w, 14f, DrawSurface.BLACK);

        String cityTitle = s.fitText(city.locationName, w * 0.50f, 36f, true);
        s.drawTextTop(cityTitle, x + 18f, y + 10f, 36f, true, DrawSurface.WHITE, DrawSurface.Align.LEFT);

        String metaRight = String.format(Locale.US, "%s · %s–%s", city.description, city.sunrise, city.sunset);
        s.drawTextTop(s.fitText(metaRight, w * 0.48f, 24f, true), x + w - 16f, y + 18f, 24f, true, DrawSurface.WHITE, DrawSurface.Align.RIGHT);

        float pad = 14f;
        float innerX = x + pad;
        float innerW = w - pad * 2f;
        float curY = y + titleH + (compact ? 8f : 10f);

        // 2. 核心即時區 + 2x2 環境指標
        float heroH = compact ? 176f : 190f;
        drawHeroBlock(s, city, innerX, curY, innerW, heroH, compact);
        curY += heroH + (compact ? 6f : 10f);

        // 分隔線
        s.drawLine(innerX, curY, innerX + innerW, curY, 1.5f, DrawSurface.LIGHT);
        curY += (compact ? 6f : 8f);

        // 3. 未來 24 小時氣溫折線＋視覺化降雨長條圖
        float dailyH = compact ? 214f : 230f;
        float chartBottom = y + h - pad - dailyH - (compact ? 8f : 12f);
        float chartH = Math.max(200f, chartBottom - curY);
        drawHourlyChart(s, city.hourly, innerX, curY, innerW, chartH);

        // 4. 未來 4 天預報橫列（含大字＋視覺化降雨進度條）
        float dailyTop = y + h - pad - dailyH;
        drawDailyForecastRow(s, city.daily, innerX, dailyTop, innerW, dailyH);
    }

    private static void drawHeroBlock(
            DrawSurface s,
            WeatherModels.CityWeather city,
            float x,
            float y,
            float w,
            float h,
            boolean compact
    ) {
        // 左側：大型向量天氣圖示
        float iconAreaW = 114f;
        WeatherIconPainter.drawWeatherIcon(s, city.icon, x + iconAreaW * 0.48f, y + h * 0.46f, compact ? 102f : 108f);

        // 中央：超大即時溫度 + 體感 + 今日高低溫
        float tempX = x + iconAreaW + 6f;
        String tempStr = String.format(Locale.US, "%d°", Math.round(city.currentTemp));
        s.drawTextTop(tempStr, tempX, y - (compact ? 10f : 6f), compact ? 98f : 106f, true, DrawSurface.BLACK, DrawSurface.Align.LEFT);

        String feelsStr = String.format(Locale.US, "體感 %d°", Math.round(city.apparentTemp));
        String rangeStr = String.format(Locale.US, "%d°~%d°", Math.round(city.todayMin), Math.round(city.todayMax));
        s.drawTextTop(feelsStr, tempX + 4f, y + h - (compact ? 70f : 76f), compact ? 26f : 27f, true, DrawSurface.DARK, DrawSurface.Align.LEFT);
        s.drawTextTop(rangeStr, tempX + 4f, y + h - (compact ? 38f : 42f), compact ? 29f : 30f, true, DrawSurface.BLACK, DrawSurface.Align.LEFT);

        // 右側：2x2 放大環境指標小卡
        float gridW = 326f;
        float gridX = x + w - gridW;
        float cellGap = 10f;
        float cellW = (gridW - cellGap) / 2f;
        float cellH = (h - cellGap) / 2f;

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

        drawRainMetricTile(s, gridX, y, cellW, cellH, "今日降雨", city.todayPrecipProb, compact);
        drawMetricTile(s, gridX + cellW + cellGap, y, cellW, cellH, "相對濕度", humidVal, compact);
        drawMetricTile(s, gridX, y + cellH + cellGap, cellW, cellH, "紫外線 UVI", uvVal, compact);
        drawMetricTile(s, gridX + cellW + cellGap, y + cellH + cellGap, cellW, cellH, aqiLabel, aqiVal, compact);
    }

    private static void drawRainMetricTile(
            DrawSurface s,
            float x,
            float y,
            float w,
            float h,
            String label,
            int prob,
            boolean compact
    ) {
        s.fillRoundRect(x, y, w, h, 8f, DrawSurface.SOFT_BG);
        s.strokeRoundRect(x, y, w, h, 8f, 1.8f, DrawSurface.DARK);
        s.drawTextTop(label, x + 10f, y + (compact ? 4f : 6f), 21f, true, DrawSurface.DARK, DrawSurface.Align.LEFT);
        if (prob >= MIN_DISPLAY_RAIN_PROB) {
            s.drawTextTop(prob + "%", x + w - 10f, y + (compact ? 25f : 28f), compact ? 29f : 31f, true, DrawSurface.BLACK, DrawSurface.Align.RIGHT);
            WeatherIconPainter.drawDroplet(s, x + 22f, y + (compact ? 43f : 48f), 21f, rainGrayscaleColor(prob));
        } else {
            s.drawTextTop("<10%", x + w - 10f, y + (compact ? 25f : 28f), compact ? 27f : 29f, true, DrawSurface.MID, DrawSurface.Align.RIGHT);
        }
        drawRainBar(s, x + 10f, y + h - (compact ? 16f : 18f), w - 20f, 11f, prob);
    }

    private static void drawMetricTile(
            DrawSurface s,
            float x,
            float y,
            float w,
            float h,
            String label,
            String value,
            boolean compact
    ) {
        s.fillRoundRect(x, y, w, h, 8f, DrawSurface.SOFT_BG);
        s.strokeRoundRect(x, y, w, h, 8f, 1.6f, DrawSurface.LIGHT);
        s.drawTextTop(label, x + 10f, y + (compact ? 5f : 7f), 21f, true, DrawSurface.MID, DrawSurface.Align.LEFT);
        float valSize = compact ? 29f : 31f;
        String fitVal = s.fitText(value, w - 18f, valSize, true);
        s.drawTextTop(fitVal, x + 10f, y + h - (compact ? 42f : 46f), valSize, true, DrawSurface.BLACK, DrawSurface.Align.LEFT);
    }

    private static void drawHourlyChart(
            DrawSurface s,
            List<WeatherModels.HourlyPoint> hourly,
            float x,
            float y,
            float w,
            float h
    ) {
        // 放大區段標題與右側圖例（含 3 階灰階降雨圖示，與下方進度條灰階完全一致）
        s.drawTextTop("未來 24 小時趨勢", x, y - 2f, 28f, true, DrawSurface.BLACK, DrawSurface.Align.LEFT);

        float legRight = x + w;
        s.drawTextTop("降雨%", legRight, y + 2f, 23f, true, DrawSurface.DARK, DrawSurface.Align.RIGHT);
        float wRain = s.measureText("降雨%", 23f, true);
        float rampRight = legRight - wRain - 8f;
        float barBaseY = y + 26f;
        // 3 階遞增灰階柱圖例：淺灰(10-24%)、中灰(25-49%)、純黑(≥50%)
        s.fillRect(rampRight - 27f, barBaseY - 9f, 7f, 9f, DrawSurface.LIGHT);
        s.strokeRect(rampRight - 27f, barBaseY - 9f, 7f, 9f, 1.2f, DrawSurface.BLACK);
        s.fillRect(rampRight - 18f, barBaseY - 14f, 7f, 14f, DrawSurface.MID);
        s.strokeRect(rampRight - 18f, barBaseY - 14f, 7f, 14f, 1.2f, DrawSurface.BLACK);
        s.fillRect(rampRight - 9f, barBaseY - 19f, 7f, 19f, DrawSurface.BLACK);
        s.strokeRect(rampRight - 9f, barBaseY - 19f, 7f, 19f, 1.2f, DrawSurface.BLACK);

        float tempLegRight = rampRight - 42f;
        s.drawTextTop("氣溫", tempLegRight, y + 2f, 23f, true, DrawSurface.BLACK, DrawSurface.Align.RIGHT);
        float wTemp = s.measureText("氣溫", 23f, true);
        s.drawLine(tempLegRight - wTemp - 36f, y + 17f, tempLegRight - wTemp - 8f, y + 17f, 4f, DrawSurface.BLACK);
        s.fillCircle(tempLegRight - wTemp - 22f, y + 17f, 5.5f, DrawSurface.WHITE);
        s.strokeCircle(tempLegRight - wTemp - 22f, y + 17f, 5.5f, 2.8f, DrawSurface.BLACK);

        if (hourly == null || hourly.size() < 2) {
            s.drawTextTop("無逐時預報資料", x + w / 2f, y + h * 0.48f, 26f, true, DrawSurface.MID, DrawSurface.Align.CENTER);
            return;
        }

        int n = Math.min(8, hourly.size());
        float chartTop = y + 38f;
        float labelAxisY = y + h - 31f;
        float rainBottom = labelAxisY - 6f;
        // 降雨柱狀區約佔 31% 圖表高度，上方預留充裕空間給 24px 粗體 % 與 29px 粗體溫度（即使最低溫＋100%降雨也不重疊）
        float rainMaxH = Math.max(46f, (rainBottom - chartTop) * 0.31f);
        float tempTop = chartTop + 38f;
        float tempBottom = rainBottom - rainMaxH - 38f;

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

        // 底軸與 50% 降雨虛線參考線
        s.drawLine(x, rainBottom, x + w, rainBottom, 2.2f, DrawSurface.BLACK);
        float fiftyY = rainBottom - rainMaxH * 0.5f;
        for (float dx = x; dx < x + w - 8f; dx += 14f) {
            s.drawLine(dx, fiftyY, Math.min(x + w, dx + 6f), fiftyY, 1.3f, DrawSurface.LIGHT);
        }

        float padX = 36f;
        float usableW = w - padX * 2f;
        float stepX = usableW / (n - 1);

        float[] px = new float[n];
        float[] py = new float[n];

        for (int i = 0; i < n; i++) {
            WeatherModels.HourlyPoint pt = hourly.get(i);
            px[i] = x + padX + stepX * i;
            double norm = (pt.temp - minT) / (maxT - minT);
            py[i] = tempBottom - (float) (norm * Math.max(26f, tempBottom - tempTop));

            // 降雨機率柱狀條與 24px 粗體百分比（≥10% 才顯示，並與下方進度條共用同一套 3 階灰階：10-24%淺灰 / 25-49%中灰 / ≥50%純黑）
            int prob = Math.max(0, Math.min(100, pt.precipProb));
            float barW = Math.min(44f, stepX * 0.56f);
            if (prob >= MIN_DISPLAY_RAIN_PROB) {
                float barH = Math.max(10f, (prob / 100f) * rainMaxH);
                int barColor = rainGrayscaleColor(prob);
                s.fillRect(px[i] - barW / 2f, rainBottom - barH, barW, barH, barColor);
                s.strokeRect(px[i] - barW / 2f, rainBottom - barH, barW, barH, 1.8f, DrawSurface.BLACK);

                int txtColor = prob >= 50 ? DrawSurface.BLACK : DrawSurface.DARK;
                s.drawTextTop(prob + "%", px[i], rainBottom - barH - 30f, 24f, true, txtColor, DrawSurface.Align.CENTER);
            }

            // X 軸時間標籤（25px 粗體）
            s.drawTextTop(pt.timeLabel, px[i], labelAxisY, 25f, true, DrawSurface.BLACK, DrawSurface.Align.CENTER);
        }

        // 氣溫折線與 29px 粗體數字
        for (int i = 0; i < n - 1; i++) {
            s.drawLine(px[i], py[i], px[i + 1], py[i + 1], 4.5f, DrawSurface.BLACK);
        }
        for (int i = 0; i < n; i++) {
            s.fillCircle(px[i], py[i], 6.5f, DrawSurface.WHITE);
            s.strokeCircle(px[i], py[i], 6.5f, 3.4f, DrawSurface.BLACK);
            String tLabel = String.format(Locale.US, "%d°", Math.round(hourly.get(i).temp));
            s.drawTextTop(tLabel, px[i], py[i] - 42f, 29f, true, DrawSurface.BLACK, DrawSurface.Align.CENTER);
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

        float gap = 10f;
        float cardW = (w - gap * (count - 1)) / count;

        for (int i = 0; i < count; i++) {
            WeatherModels.DailyForecast d = daily.get(i);
            float cx = x + i * (cardW + gap);
            s.fillRoundRect(cx, y, cardW, h, 10f, DrawSurface.WHITE);
            s.strokeRoundRect(cx, y, cardW, h, 10f, 2f, DrawSurface.BLACK);

            float center = cx + cardW / 2f;
            s.drawTextTop(d.weekdayLabel, center, y + 8f, 28f, true, DrawSurface.BLACK, DrawSurface.Align.CENTER);

            WeatherIconPainter.drawWeatherIcon(s, d.icon, center, y + 76f, 56f);

            String tempRange = String.format(Locale.US, "%d°/%d°", Math.round(d.tempMax), Math.round(d.tempMin));
            s.drawTextTop(tempRange, center, y + h - 102f, 28f, true, DrawSurface.BLACK, DrawSurface.Align.CENTER);

            // 降雨機率視覺化區（≥10% 才顯示水滴＋粗體百分比＋灰階降雨量條；<10% 保持清爽留白）
            if (d.precipProb >= MIN_DISPLAY_RAIN_PROB) {
                String pStr = d.precipProb + "%";
                float pW = s.measureText(pStr, 24f, true);
                float totalW = 22f + pW;
                float startX = center - totalW / 2f;
                WeatherIconPainter.drawDroplet(s, startX + 8f, y + h - 46f, 21f, rainGrayscaleColor(d.precipProb));
                s.drawTextTop(pStr, startX + 21f, y + h - 62f, 24f, true, d.precipProb >= 50 ? DrawSurface.BLACK : DrawSurface.DARK, DrawSurface.Align.LEFT);

                drawRainBar(s, cx + 12f, y + h - 24f, cardW - 24f, 14f, d.precipProb);
            }
        }
    }

    /**
     * 統一的電子紙 3 階降雨灰階分級（24H 柱狀圖、4 日預報條與今日降雨共用）：
     * ≥50% 純黑、25%–49% 中灰、10%–24% 淺灰。
     */
    private static int rainGrayscaleColor(int prob) {
        if (prob >= 50) return DrawSurface.BLACK;
        if (prob >= 25) return DrawSurface.MID;
        return DrawSurface.LIGHT;
    }

    /**
     * 高對比電子紙視覺化降雨機率進度條（10%–100% 依 3 階灰階填色，中央帶 50% 刻度線）。
     */
    private static void drawRainBar(DrawSurface s, float x, float y, float w, float h, int prob) {
        int clamped = Math.max(0, Math.min(100, prob));
        float r = h / 2f;
        s.fillRoundRect(x, y, w, h, r, DrawSurface.WHITE);
        if (clamped >= MIN_DISPLAY_RAIN_PROB) {
            float fillW = Math.max(h * 0.7f, w * (clamped / 100f));
            s.fillRoundRect(x, y, Math.min(w, fillW), h, r, rainGrayscaleColor(clamped));
        }
        s.strokeRoundRect(x, y, w, h, r, 1.8f, DrawSurface.BLACK);
        // 50% 刻度線（若已填滿黑底則畫白線，否則畫深灰線）
        float midX = x + w * 0.5f;
        int tickColor = clamped >= 52 ? DrawSurface.WHITE : DrawSurface.DARK;
        s.drawLine(midX, y + 2f, midX, y + h - 2f, 1.5f, tickColor);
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
        s.strokeRoundRect(x, y, w, h, 12f, 2.2f, DrawSurface.BLACK);

        // 左側「生活建議」黑底膠囊標籤
        float badgeW = 114f;
        float badgeH = 44f;
        s.fillRoundRect(x + 14f, y + (h - badgeH) / 2f, badgeW, badgeH, 8f, DrawSurface.BLACK);
        s.drawTextTop("生活建議", x + 14f + badgeW / 2f, y + (h - 30f) / 2f - 1f, 24f, true, DrawSurface.WHITE, DrawSurface.Align.CENTER);

        String advice = DualCityAdvisor.buildAdvice(snap.cityOne, snap.cityTwo);
        String fit = s.fitText(advice, w - badgeW - 42f, 28f, true);
        s.drawTextTop(fit, x + badgeW + 26f, y + (h - 34f) / 2f - 1f, 28f, true, DrawSurface.BLACK, DrawSurface.Align.LEFT);
    }
}
