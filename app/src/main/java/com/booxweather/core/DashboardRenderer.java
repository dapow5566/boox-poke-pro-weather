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
    private static final double MIN_DISPLAY_RAIN_MM = 0.5;
    private static final int RAIN_TEXT_LIGHT = 0xFF7A7A7A;
    private static final int FEELS_LINE_COLOR = 0xFF888888;
    private static final int FEELS_TEXT_COLOR = 0xFF666666;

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
        float titleH = 64f;
        s.fillRoundRect(x, y, w, titleH, 14f, DrawSurface.BLACK);
        // 補平底角讓它與下方內容緊密接合
        s.fillRect(x, y + titleH - 14f, w, 14f, DrawSurface.BLACK);

        String cityTitle = s.fitText(city.locationName, w * 0.50f, 36f, true);
        s.drawTextTop(cityTitle, x + 18f, y + 9f, 36f, true, DrawSurface.WHITE, DrawSurface.Align.LEFT);

        String metaRight = String.format(Locale.US, "%s · %s–%s", city.description, city.sunrise, city.sunset);
        s.drawTextTop(s.fitText(metaRight, w * 0.48f, 24f, true), x + w - 16f, y + 17f, 24f, true, DrawSurface.WHITE, DrawSurface.Align.RIGHT);

        float pad = 14f;
        float innerX = x + pad;
        float innerW = w - pad * 2f;
        float curY = y + titleH + (compact ? 5f : 7f);

        // 2. 核心即時區 + 2x2 環境指標
        float heroH = compact ? 158f : 174f;
        drawHeroBlock(s, city, innerX, curY, innerW, heroH, compact);
        curY += heroH + (compact ? 5f : 7f);

        // 分隔線
        s.drawLine(innerX, curY, innerX + innerW, curY, 1.5f, DrawSurface.LIGHT);
        curY += (compact ? 5f : 6f);

        // 3. 未來 24 小時氣溫＋淺色體感雙曲線＋視覺化降雨長條圖＋齊平雨量列
        float dailyH = compact ? 212f : 230f;
        float chartBottom = y + h - pad - dailyH - (compact ? 6f : 9f);
        float chartH = Math.max(240f, chartBottom - curY);
        drawHourlyChart(s, city.hourly, innerX, curY, innerW, chartH, compact);

        // 4. 未來 4 天預報橫列（三層置中：💧% → 3 階灰階進度條 → 純數字日雨量）
        float dailyTop = y + h - pad - dailyH;
        drawDailyForecastRow(s, city.daily, innerX, dailyTop, innerW, dailyH, compact);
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
        float iconAreaW = 112f;
        WeatherIconPainter.drawWeatherIcon(s, city.icon, x + iconAreaW * 0.48f, y + h * 0.46f, compact ? 96f : 104f);

        // 中央：超大即時溫度 + 體感 + 今日高低溫
        float tempX = x + iconAreaW + 6f;
        String tempStr = String.format(Locale.US, "%d°", Math.round(city.currentTemp));
        s.drawTextTop(tempStr, tempX, y - (compact ? 11f : 9f), compact ? 92f : 100f, true, DrawSurface.BLACK, DrawSurface.Align.LEFT);

        String feelsStr = String.format(Locale.US, "體感 %d°", Math.round(city.apparentTemp));
        String rangeStr = String.format(Locale.US, "%d°~%d°", Math.round(city.todayMin), Math.round(city.todayMax));
        s.drawTextTop(feelsStr, tempX + 4f, y + h - (compact ? 64f : 70f), compact ? 24f : 26f, true, DrawSurface.DARK, DrawSurface.Align.LEFT);
        s.drawTextTop(rangeStr, tempX + 4f, y + h - (compact ? 35f : 39f), compact ? 27f : 29f, true, DrawSurface.BLACK, DrawSurface.Align.LEFT);

        // 右側：2x2 放大環境指標小卡
        float gridW = 326f;
        float gridX = x + w - gridW;
        float cellGap = 9f;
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

        drawRainMetricTile(s, gridX, y, cellW, cellH, "今日降雨", city.todayPrecipProb, city.todayPrecipMm, compact);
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
            double todayMm,
            boolean compact
    ) {
        s.fillRoundRect(x, y, w, h, 8f, DrawSurface.SOFT_BG);
        s.strokeRoundRect(x, y, w, h, 8f, 1.8f, DrawSurface.DARK);
        s.drawTextTop(label, x + 8f, y + (compact ? 3f : 5f), 18f, true, DrawSurface.DARK, DrawSurface.Align.LEFT);

        int rainTxtColor = rainTextColor(prob);
        // 右上角以精巧圓角膠囊呈現今日雨量純數字（不重複印 mm 單位）
        if (todayMm >= MIN_DISPLAY_RAIN_MM) {
            String rainStr = formatRainValue(todayMm);
            float txtW = s.measureText(rainStr, 18f, true);
            float pillW = Math.max(36f, txtW + 14f);
            float pillH = 22f;
            float pillX = x + w - 7f - pillW;
            float pillY = y + (compact ? 3f : 5f);
            int pillBg = prob >= 50 ? DrawSurface.BLACK : DrawSurface.WHITE;
            int pillFg = prob >= 50 ? DrawSurface.WHITE : rainTxtColor;
            s.fillRoundRect(pillX, pillY, pillW, pillH, 5f, pillBg);
            s.strokeRoundRect(pillX, pillY, pillW, pillH, 5f, 1.2f, prob >= 50 ? DrawSurface.BLACK : rainTxtColor);
            s.drawTextTop(rainStr, pillX + pillW / 2f, pillY + 1f, 18f, true, pillFg, DrawSurface.Align.CENTER);
        }

        if (prob >= MIN_DISPLAY_RAIN_PROB) {
            s.drawTextTop(prob + "%", x + w - 10f, y + (compact ? 23f : 26f), compact ? 27f : 29f, true, rainTxtColor, DrawSurface.Align.RIGHT);
            WeatherIconPainter.drawDroplet(s, x + 22f, y + (compact ? 40f : 44f), 20f, rainGrayscaleColor(prob));
        } else {
            s.drawTextTop("<10%", x + w - 10f, y + (compact ? 23f : 26f), compact ? 25f : 27f, true, DrawSurface.MID, DrawSurface.Align.RIGHT);
        }
        drawRainBar(s, x + 10f, y + h - (compact ? 14f : 16f), w - 20f, 10f, prob);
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
        s.drawTextTop(label, x + 10f, y + (compact ? 4f : 5f), 20f, true, DrawSurface.MID, DrawSurface.Align.LEFT);
        float valSize = compact ? 27f : 29f;
        String fitVal = s.fitText(value, w - 18f, valSize, true);
        s.drawTextTop(fitVal, x + 10f, y + h - (compact ? 38f : 42f), valSize, true, DrawSurface.BLACK, DrawSurface.Align.LEFT);
    }

    private static void drawHourlyChart(
            DrawSurface s,
            List<WeatherModels.HourlyPoint> hourly,
            float x,
            float y,
            float w,
            float h,
            boolean compact
    ) {
        // 放大區段標題與三合一圖例：—○— 氣溫   --○-- 體感   ▮ 降雨
        s.drawTextTop("未來 24 小時趨勢", x, y - 2f, 26f, true, DrawSurface.BLACK, DrawSurface.Align.LEFT);

        float legRight = x + w;
        float legY = y + 3f;
        float legFont = 20f;

        // 1. 降雨 3 階灰階柱圖例
        String rainLeg = "降雨";
        s.drawTextTop(rainLeg, legRight, legY, legFont, true, DrawSurface.DARK, DrawSurface.Align.RIGHT);
        float wRain = s.measureText(rainLeg, legFont, true);
        float rampRight = legRight - wRain - 6f;
        float barBaseY = y + 24f;
        s.fillRect(rampRight - 24f, barBaseY - 8f, 6f, 8f, DrawSurface.LIGHT);
        s.strokeRect(rampRight - 24f, barBaseY - 8f, 6f, 8f, 1.1f, DrawSurface.BLACK);
        s.fillRect(rampRight - 16f, barBaseY - 13f, 6f, 13f, DrawSurface.MID);
        s.strokeRect(rampRight - 16f, barBaseY - 13f, 6f, 13f, 1.1f, DrawSurface.BLACK);
        s.fillRect(rampRight - 8f, barBaseY - 17f, 6f, 17f, DrawSurface.BLACK);
        s.strokeRect(rampRight - 8f, barBaseY - 17f, 6f, 17f, 1.1f, DrawSurface.BLACK);

        // 2. 體感溫度圖例（淺灰虛線）
        float feelsRight = rampRight - 36f;
        s.drawTextTop("體感", feelsRight, legY, legFont, true, FEELS_TEXT_COLOR, DrawSurface.Align.RIGHT);
        float wFeels = s.measureText("體感", legFont, true);
        float flX2 = feelsRight - wFeels - 6f;
        float flX1 = flX2 - 26f;
        float flY = y + 16f;
        drawDashedLine(s, flX1, flY, flX2, flY, 3f, FEELS_LINE_COLOR, 6f, 4f);
        s.fillCircle((flX1 + flX2) / 2f, flY, 4.2f, DrawSurface.WHITE);
        s.strokeCircle((flX1 + flX2) / 2f, flY, 4.2f, 2.2f, FEELS_LINE_COLOR);

        // 3. 實測氣溫圖例（粗黑實線）
        float tempRight = flX1 - 14f;
        s.drawTextTop("氣溫", tempRight, legY, legFont, true, DrawSurface.BLACK, DrawSurface.Align.RIGHT);
        float wTemp = s.measureText("氣溫", legFont, true);
        float tlX2 = tempRight - wTemp - 6f;
        float tlX1 = tlX2 - 26f;
        s.drawLine(tlX1, flY, tlX2, flY, 4f, DrawSurface.BLACK);
        s.fillCircle((tlX1 + tlX2) / 2f, flY, 4.8f, DrawSurface.WHITE);
        s.strokeCircle((tlX1 + tlX2) / 2f, flY, 4.8f, 2.5f, DrawSurface.BLACK);

        if (hourly == null || hourly.size() < 2) {
            s.drawTextTop("無逐時預報資料", x + w / 2f, y + h * 0.48f, 26f, true, DrawSurface.MID, DrawSurface.Align.CENTER);
            return;
        }

        int n = Math.min(8, hourly.size());
        float chartTop = y + 32f;

        // 底部排版：黑底軸 → 時間(23px Bold) → 齊平雨量純數字列(21px Bold)，清爽不與柱頂或虛線打架
        float rainRowY = y + h - (compact ? 25f : 27f);
        float labelAxisY = rainRowY - (compact ? 27f : 29f);
        float rainBottom = labelAxisY - 4f;
        float rainMaxH = Math.max(40f, (rainBottom - chartTop) * 0.22f);

        // 雙溫度曲線垂直區域：上方留 34px 給黑字氣溫，下方留 30px 給淺灰體感字，再與柱頂 % 保持寬裕間距
        float tempTop = chartTop + 34f;
        float tempBottom = rainBottom - rainMaxH - 64f;

        double minT = Double.MAX_VALUE;
        double maxT = -Double.MAX_VALUE;
        boolean hasApparent = false;
        for (int i = 0; i < n; i++) {
            WeatherModels.HourlyPoint pt = hourly.get(i);
            if (pt.temp < minT) minT = pt.temp;
            if (pt.temp > maxT) maxT = pt.temp;
            if (!Double.isNaN(pt.apparentTemp)) {
                hasApparent = true;
                if (pt.apparentTemp < minT) minT = pt.apparentTemp;
                if (pt.apparentTemp > maxT) maxT = pt.apparentTemp;
            }
        }
        if (maxT - minT < 3.0) {
            double mid = (maxT + minT) / 2.0;
            minT = mid - 1.5;
            maxT = mid + 1.5;
        }

        // 簡潔底軸（不再繪製橫穿柱頂文字的虛線）
        s.drawLine(x, rainBottom, x + w, rainBottom, 2.2f, DrawSurface.BLACK);

        float padLeft = 36f;
        float padRight = 34f;
        float usableW = w - padLeft - padRight;
        float stepX = usableW / (n - 1);

        float[] px = new float[n];
        float[] pyTemp = new float[n];
        float[] pyFeels = new float[n];
        float tempSpan = Math.max(30f, tempBottom - tempTop);

        for (int i = 0; i < n; i++) {
            WeatherModels.HourlyPoint pt = hourly.get(i);
            px[i] = x + padLeft + stepX * i;
            pyTemp[i] = tempBottom - (float) (((pt.temp - minT) / (maxT - minT)) * tempSpan);
            pyFeels[i] = Double.isNaN(pt.apparentTemp)
                    ? Float.NaN
                    : (tempBottom - (float) (((pt.apparentTemp - minT) / (maxT - minT)) * tempSpan));

            int prob = Math.max(0, Math.min(100, pt.precipProb));
            boolean showBar = prob >= MIN_DISPLAY_RAIN_PROB;
            boolean showMm = pt.precipMm >= MIN_DISPLAY_RAIN_MM;
            float barW = Math.min(42f, stepX * 0.54f);
            int txtColor = rainTextColor(prob);

            if (showBar) {
                float barH = Math.max(10f, (prob / 100f) * rainMaxH);
                s.fillRect(px[i] - barW / 2f, rainBottom - barH, barW, barH, rainGrayscaleColor(prob));
                s.strokeRect(px[i] - barW / 2f, rainBottom - barH, barW, barH, 1.8f, DrawSurface.BLACK);
                s.drawTextTop(prob + "%", px[i], rainBottom - barH - 27f, 22f, true, txtColor, DrawSurface.Align.CENTER);
            }

            // X 軸時間標籤
            s.drawTextTop(pt.timeLabel, px[i], labelAxisY, 23f, true, DrawSurface.BLACK, DrawSurface.Align.CENTER);

            // 齊平雨量純數字列（≥0.5 顯示，不重複印 mm；顏色隨 3 階灰階同步；≥5 加淺底框一眼聚焦）
            if (showMm) {
                String valText = formatRainValue(pt.precipMm);
                if (pt.precipMm >= 5.0) {
                    float tw = s.measureText(valText, 21f, true);
                    s.fillRoundRect(px[i] - tw / 2f - 6f, rainRowY - 1f, tw + 12f, 25f, 5f, DrawSurface.SOFT_BG);
                }
                s.drawTextTop(valText, px[i], rainRowY, 21f, true, txtColor, DrawSurface.Align.CENTER);
            }
        }

        // 先畫較淺色虛線的體感溫度曲線（下層，保持視覺層次清晰）
        if (hasApparent) {
            for (int i = 0; i < n - 1; i++) {
                if (!Float.isNaN(pyFeels[i]) && !Float.isNaN(pyFeels[i + 1])) {
                    drawDashedLine(s, px[i], pyFeels[i], px[i + 1], pyFeels[i + 1], 3.0f, FEELS_LINE_COLOR, 9f, 5f);
                }
            }
        }

        // 再畫主氣溫粗黑實線
        for (int i = 0; i < n - 1; i++) {
            s.drawLine(px[i], pyTemp[i], px[i + 1], pyTemp[i + 1], 4.2f, DrawSurface.BLACK);
        }

        // 繪製節點與上下防重疊數值標籤（氣溫在上方黑字，體感在線下方淺灰字）
        float tempFont = compact ? 25f : 26f;
        float feelsFont = compact ? 20f : 21f;
        for (int i = 0; i < n; i++) {
            boolean hasPointFeels = !Float.isNaN(pyFeels[i]);
            if (hasPointFeels) {
                s.fillCircle(px[i], pyFeels[i], 4.5f, DrawSurface.WHITE);
                s.strokeCircle(px[i], pyFeels[i], 4.5f, 2.3f, FEELS_LINE_COLOR);
            }

            s.fillCircle(px[i], pyTemp[i], 6.0f, DrawSurface.WHITE);
            s.strokeCircle(px[i], pyTemp[i], 6.0f, 3.2f, DrawSurface.BLACK);

            String tLabel = String.format(Locale.US, "%d°", Math.round(hourly.get(i).temp));
            float aboveOffset = compact ? 35f : 37f;
            if (hasPointFeels) {
                String fLabel = String.format(Locale.US, "%d°", Math.round(hourly.get(i).apparentTemp));
                float upperNodeY = Math.min(pyTemp[i], pyFeels[i]);
                float lowerNodeY = Math.max(pyTemp[i], pyFeels[i]);
                boolean closeCross = (pyFeels[i] < pyTemp[i]) && ((pyTemp[i] - pyFeels[i]) < 36f);
                float tempLabelY = closeCross ? (upperNodeY - aboveOffset) : (pyTemp[i] - aboveOffset);
                float feelsLabelY = closeCross ? (lowerNodeY + 9f) : (pyFeels[i] + 9f);
                s.drawTextTop(tLabel, px[i], tempLabelY, tempFont, true, DrawSurface.BLACK, DrawSurface.Align.CENTER);
                s.drawTextTop(fLabel, px[i], feelsLabelY, feelsFont, true, FEELS_TEXT_COLOR, DrawSurface.Align.CENTER);
            } else {
                s.drawTextTop(tLabel, px[i], pyTemp[i] - aboveOffset, tempFont, true, DrawSurface.BLACK, DrawSurface.Align.CENTER);
            }
        }
    }

    private static void drawDashedLine(
            DrawSurface s,
            float x1,
            float y1,
            float x2,
            float y2,
            float strokeWidth,
            int color,
            float dashLen,
            float gapLen
    ) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float dist = (float) Math.hypot(dx, dy);
        if (dist < 0.5f) return;
        float ux = dx / dist;
        float uy = dy / dist;
        float pos = 0f;
        while (pos < dist) {
            float end = Math.min(dist, pos + dashLen);
            s.drawLine(x1 + ux * pos, y1 + uy * pos, x1 + ux * end, y1 + uy * end, strokeWidth, color);
            pos += dashLen + gapLen;
        }
    }

    private static void drawDailyForecastRow(
            DrawSurface s,
            List<WeatherModels.DailyForecast> daily,
            float x,
            float y,
            float w,
            float h,
            boolean compact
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
            s.drawTextTop(d.weekdayLabel, center, y + 6f, 27f, true, DrawSurface.BLACK, DrawSurface.Align.CENTER);
            WeatherIconPainter.drawWeatherIcon(s, d.icon, center, y + (compact ? 62f : 68f), compact ? 46f : 52f);

            String tempRange = String.format(Locale.US, "%d°/%d°", Math.round(d.tempMax), Math.round(d.tempMin));
            s.drawTextTop(tempRange, center, y + h - (compact ? 114f : 120f), 27f, true, DrawSurface.BLACK, DrawSurface.Align.CENTER);

            // 三層置中分層：上方 💧機率% → 中間滿寬 3 階灰階進度條 → 下方置中純數字日雨量（≥0.5 顯示，不重複印 mm）
            boolean showProb = d.precipProb >= MIN_DISPLAY_RAIN_PROB;
            boolean showMm = d.precipSumMm >= MIN_DISPLAY_RAIN_MM;
            if (showProb || showMm) {
                int txtColor = rainTextColor(d.precipProb);
                if (showProb) {
                    String pStr = d.precipProb + "%";
                    float pW = s.measureText(pStr, 22f, true);
                    float startX = center - (20f + pW) / 2f;
                    WeatherIconPainter.drawDroplet(s, startX + 7f, y + h - (compact ? 66f : 70f), 19f, rainGrayscaleColor(d.precipProb));
                    s.drawTextTop(pStr, startX + 19f, y + h - (compact ? 80f : 84f), 22f, true, txtColor, DrawSurface.Align.LEFT);
                }

                drawRainBar(s, cx + 12f, y + h - (compact ? 46f : 49f), cardW - 24f, 13f, d.precipProb);

                if (showMm) {
                    String valStr = formatRainValue(d.precipSumMm);
                    float valFont = 23f;
                    if (d.precipSumMm >= 10.0) {
                        float tw = s.measureText(valStr, valFont, true);
                        s.fillRoundRect(center - tw / 2f - 8f, y + h - (compact ? 31f : 32f), tw + 16f, 26f, 6f, DrawSurface.SOFT_BG);
                    }
                    s.drawTextTop(valStr, center, y + h - (compact ? 30f : 31f), valFont, true, txtColor, DrawSurface.Align.CENTER);
                }
            }
        }
    }

    /**
     * 精簡高可讀雨量純數字格式（統一省略 mm 單位）：0.5–9.9 保留 1 位小數（如 1.4），≥10 四捨五入整數（如 14）。
     */
    static String formatRainValue(double mm) {
        if (mm < 10.0) {
            return String.format(Locale.US, "%.1f", mm);
        }
        return String.format(Locale.US, "%d", Math.round(mm));
    }

    /**
     * 統一的電子紙 3 階降雨灰階分級（24H 柱狀圖、4 日預報條與水滴共用）：
     * ≥50% 純黑、25%–49% 中灰、10%–24% 淺灰。
     */
    private static int rainGrayscaleColor(int prob) {
        if (prob >= 50) return DrawSurface.BLACK;
        if (prob >= 25) return DrawSurface.MID;
        return DrawSurface.LIGHT;
    }

    /**
     * 與 3 階降雨柱狀圖同步的文字深淺（確保 10–24% 淺階在電子紙白底上仍清晰可讀）：
     * ≥50% 純黑(#000000)、25%–49% 中灰(#6E6E6E)、<25% 淺中灰(#7A7A7A)。
     */
    private static int rainTextColor(int prob) {
        if (prob >= 50) return DrawSurface.BLACK;
        if (prob >= 25) return DrawSurface.MID;
        return RAIN_TEXT_LIGHT;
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
