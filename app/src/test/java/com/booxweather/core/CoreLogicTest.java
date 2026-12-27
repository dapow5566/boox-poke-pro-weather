package com.booxweather.core;

import org.junit.Test;

import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class CoreLogicTest {

    @Test
    public void testScheduleMultiSlotSortingAndNextTrigger() {
        List<ScheduleCalculator.TimeSlot> slots = ScheduleCalculator.parseSlots("22:30, 06:30, 12:30, 06:30, invalid, 18:30");
        assertEquals(4, slots.size());
        assertEquals("06:30", slots.get(0).format());
        assertEquals("12:30", slots.get(1).format());
        assertEquals("18:30", slots.get(2).format());
        assertEquals("22:30", slots.get(3).format());

        TimeZone tz = TimeZone.getTimeZone("Asia/Taipei");
        Calendar cal = Calendar.getInstance(tz);
        cal.set(2026, Calendar.DECEMBER, 19, 13, 0, 0);
        cal.set(Calendar.MILLISECOND, 0);

        ScheduleCalculator.NextTrigger next = ScheduleCalculator.computeNextTrigger(cal.getTimeInMillis(), slots, tz);
        assertFalse(next.isTomorrow);
        assertEquals("18:30", next.slot.format());

        // 過完最後一個時段 -> 應排程至明日首班 06:30
        cal.set(2026, Calendar.DECEMBER, 19, 22, 30, 0);
        ScheduleCalculator.NextTrigger tomorrow = ScheduleCalculator.computeNextTrigger(cal.getTimeInMillis(), slots, tz);
        assertTrue(tomorrow.isTomorrow);
        assertEquals("06:30", tomorrow.slot.format());
    }

    @Test
    public void testTaiwanLocationsCatalogDefaults() {
        List<LocationConfig> all = TaiwanLocationsCatalog.getAll();
        assertTrue(all.size() >= 30);
        assertEquals("台中市南屯區", all.get(0).name);
        assertEquals("苗栗縣三義鄉", all.get(1).name);
        for (LocationConfig loc : all) {
            assertTrue("緯度異常: " + loc.name, loc.latitude > 21.5 && loc.latitude < 26.5);
            assertTrue("經度異常: " + loc.name, loc.longitude > 118.0 && loc.longitude < 122.5);
            assertFalse(loc.alertKeywords.isEmpty());
        }
    }

    @Test
    public void testGeocodingParserTaiwanAndOverseas() {
        String sample = "{"
                + "\"results\": ["
                + "  {\"name\":\"三義鄉\",\"latitude\":24.4131,\"longitude\":120.7704,\"country_code\":\"TW\",\"country\":\"台灣\",\"admin1\":\"台灣\",\"admin2\":\"苗栗縣\",\"timezone\":\"Asia/Taipei\"},"
                + "  {\"name\":\"Tokyo\",\"latitude\":35.6895,\"longitude\":139.6917,\"country_code\":\"JP\",\"country\":\"Japan\",\"admin1\":\"Tokyo\",\"timezone\":\"Asia/Tokyo\"}"
                + "]}";
        List<GeocodingParser.Candidate> cands = GeocodingParser.parseSearchResponse(sample);
        assertEquals(2, cands.size());
        assertEquals("苗栗縣三義鄉", cands.get(0).locationConfig.name);
        assertTrue(cands.get(0).locationConfig.alertKeywords.contains("苗栗縣"));
        assertTrue(cands.get(0).locationConfig.alertKeywords.contains("三義鄉"));
        assertEquals("Tokyo", cands.get(1).locationConfig.name);
        assertTrue(cands.get(1).locationConfig.alertKeywords.isEmpty());
    }

    @Test
    public void testOpenMeteoParser() throws Exception {
        String url = OpenMeteoParser.buildForecastUrl(LocationConfig.defaultCityOne());
        assertTrue(url.contains("temperature_2m,apparent_temperature,precipitation_probability,precipitation"));
        assertTrue(url.contains("precipitation_probability_max,precipitation_sum"));

        String forecast = "{"
                + "\"current\":{\"time\":\"2026-12-19T06:30\",\"temperature_2m\":18.4,\"relative_humidity_2m\":76,\"apparent_temperature\":17.9,\"is_day\":1,\"weather_code\":2,\"wind_speed_10m\":9.5},"
                + "\"hourly\":{\"time\":[\"2026-12-19T06:00\",\"2026-12-19T07:00\",\"2026-12-19T08:00\",\"2026-12-19T09:00\",\"2026-12-19T10:00\",\"2026-12-19T11:00\",\"2026-12-19T12:00\"],"
                + "  \"temperature_2m\":[18,19,20,22,23,24,25],"
                + "  \"apparent_temperature\":[16.5,17.5,18.5,21.0,22.0,23.5,26.5],"
                + "  \"precipitation_probability\":[10,15,20,25,30,40,50],"
                + "  \"precipitation\":[0.2,0.5,0.3,1.0,2.5,0.5,4.2],"
                + "  \"weather_code\":[2,2,2,1,1,2,3]},"
                + "\"daily\":{\"time\":[\"2026-12-19\",\"2026-12-20\",\"2026-12-21\"],"
                + "  \"weather_code\":[2,61,0],"
                + "  \"temperature_2m_max\":[25.2,21.0,23.5],"
                + "  \"temperature_2m_min\":[16.1,14.8,15.0],"
                + "  \"precipitation_probability_max\":[30,75,10],"
                + "  \"precipitation_sum\":[3.4,18.5,0.0],"
                + "  \"uv_index_max\":[5.4,3.1,6.2],"
                + "  \"sunrise\":[\"2026-12-19T06:34\",\"2026-12-20T06:35\",\"2026-12-21T06:35\"],"
                + "  \"sunset\":[\"2026-12-19T17:15\",\"2026-12-20T17:16\",\"2026-12-21T17:16\"]}"
                + "}";
        String aqi = "{\"current\":{\"us_aqi\":44,\"pm2_5\":11.2}}";

        WeatherModels.CityWeather w = OpenMeteoParser.parse(LocationConfig.defaultCityOne(), forecast, aqi, 1797633000000L);
        assertEquals("台中市南屯區", w.locationName);
        assertEquals(18.4, w.currentTemp, 0.01);
        assertEquals("多雲時晴", w.description);
        assertEquals("06:34", w.sunrise);
        assertEquals("17:15", w.sunset);
        assertEquals(Integer.valueOf(44), w.usAqi);
        assertEquals("良好", w.aqiLevel);
        assertEquals(3.4, w.todayPrecipMm, 0.01);
        assertEquals(2, w.daily.size());
        assertEquals(18.5, w.daily.get(0).precipSumMm, 0.01);
        assertEquals(0.0, w.daily.get(1).precipSumMm, 0.01);
        assertEquals(3, w.hourly.size());
        // 驗證每 3 小時區間取最高降雨機率、累計總雨量(mm)與逐時體感溫度
        assertEquals(20, w.hourly.get(0).precipProb);
        assertEquals(40, w.hourly.get(1).precipProb);
        assertEquals(50, w.hourly.get(2).precipProb);
        assertEquals(1.0, w.hourly.get(0).precipMm, 0.01);
        assertEquals(4.0, w.hourly.get(1).precipMm, 0.01);
        assertEquals(4.2, w.hourly.get(2).precipMm, 0.01);
        assertEquals(16.5, w.hourly.get(0).apparentTemp, 0.01);
        assertEquals(21.0, w.hourly.get(1).apparentTemp, 0.01);
        assertEquals(26.5, w.hourly.get(2).apparentTemp, 0.01);

        // 向下相容：舊版快取缺少 apparent_temperature / precipitation / precipitation_sum 時應安全回傳 NaN / 0.0
        String legacyForecast = forecast
                .replace("\"apparent_temperature\":[16.5,17.5,18.5,21.0,22.0,23.5,26.5],", "")
                .replace("\"precipitation\":[0.2,0.5,0.3,1.0,2.5,0.5,4.2],", "")
                .replace("\"precipitation_sum\":[3.4,18.5,0.0],", "");
        WeatherModels.CityWeather legacy = OpenMeteoParser.parse(LocationConfig.defaultCityOne(), legacyForecast, aqi, 1797633000000L);
        assertEquals(0.0, legacy.todayPrecipMm, 0.001);
        assertEquals(0.0, legacy.hourly.get(0).precipMm, 0.001);
        assertEquals(0.0, legacy.daily.get(0).precipSumMm, 0.001);
        assertTrue(Double.isNaN(legacy.hourly.get(0).apparentTemp));
    }

    @Test
    public void testNcdrAlertParser() {
        String capXml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<alert xmlns=\"urn:oasis:names:tc:emergency:cap:1.2\">"
                + "  <info>"
                + "    <event>大雨特報</event>"
                + "    <severity>Moderate</severity>"
                + "    <expires>2026-12-20T12:00:00+08:00</expires>"
                + "    <headline>苗栗縣及臺中市山區大雨特報</headline>"
                + "    <area><areaDesc>苗栗縣三義鄉</areaDesc></area>"
                + "  </info>"
                + "</alert>";
        Calendar now = Calendar.getInstance(TimeZone.getTimeZone("Asia/Taipei"));
        now.set(2026, Calendar.DECEMBER, 19, 10, 0, 0);

        WeatherModels.WeatherAlert hit = NcdrAlertParser.parseCapXml(capXml, Arrays.asList("苗栗縣", "三義鄉"), now.getTimeInMillis());
        assertNotNull(hit);
        assertEquals("大雨特報", hit.event);

        // 過期警報應被忽略
        now.set(2026, Calendar.DECEMBER, 21, 10, 0, 0);
        WeatherModels.WeatherAlert expired = NcdrAlertParser.parseCapXml(capXml, Arrays.asList("苗栗縣"), now.getTimeInMillis());
        assertNull(expired);
    }

    @Test
    public void testLunarCalendarAndAdvisor() {
        Calendar cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Taipei"));
        cal.set(2026, Calendar.DECEMBER, 19, 8, 0, 0);
        WeatherModels.LunarInfo lunar = LunarCalendar.compute(cal.getTimeInMillis());
        assertTrue(lunar.lunarDateStr.startsWith("農曆"));
        assertFalse(lunar.solarTermStr.isEmpty());
        assertTrue(lunar.moonPhase >= 0.0 && lunar.moonPhase <= 1.0);

        assertEquals("南屯區", DualCityAdvisor.shortenCityName("台中市南屯區"));
        assertEquals("三義鄉", DualCityAdvisor.shortenCityName("苗栗縣三義鄉"));
    }

    @Test
    public void testPemCertLoaderParsesBundledCacert() throws Exception {
        java.io.File pemFile = new java.io.File("src/main/res/raw/cacert.pem");
        assertTrue("找不到 cacert.pem: " + pemFile.getAbsolutePath(), pemFile.isFile());
        try (java.io.FileInputStream fis = new java.io.FileInputStream(pemFile)) {
            List<java.security.cert.X509Certificate> certs = PemCertLoader.loadCertificates(fis);
            assertTrue("應載入超過 90 張有效根憑證，實際: " + certs.size(), certs.size() >= 90);
            boolean foundIsrg = false;
            for (java.security.cert.X509Certificate c : certs) {
                if (c.getSubjectX500Principal().getName().contains("ISRG Root X1")) {
                    foundIsrg = true;
                    break;
                }
            }
            assertTrue("憑證庫必須包含 Let's Encrypt ISRG Root X1", foundIsrg);
        }
    }

    @Test
    public void testScreensaverRotationModes() {
        assertEquals(90, ScreensaverRotation.resolveDegrees(ScreensaverRotation.MODE_AUTO, false));
        assertEquals(270, ScreensaverRotation.resolveDegrees(ScreensaverRotation.MODE_AUTO, true));
        assertEquals(90, ScreensaverRotation.resolveDegrees(ScreensaverRotation.MODE_CW_90, true));
        assertEquals(270, ScreensaverRotation.resolveDegrees(ScreensaverRotation.MODE_CCW_90, false));
        assertEquals(0, ScreensaverRotation.resolveDegrees(ScreensaverRotation.MODE_NONE, false));

        // BOOX 實體面板 standby-1..3.png 原生方向（實機驗證：一般橫向 0°、反向橫向 180°）
        assertEquals(0, ScreensaverRotation.resolveBooxStandbyDegrees(ScreensaverRotation.MODE_AUTO, false));
        assertEquals(180, ScreensaverRotation.resolveBooxStandbyDegrees(ScreensaverRotation.MODE_AUTO, true));
        assertEquals(0, ScreensaverRotation.resolveBooxStandbyDegrees(ScreensaverRotation.MODE_CW_90, true));
        assertEquals(180, ScreensaverRotation.resolveBooxStandbyDegrees(ScreensaverRotation.MODE_CCW_90, false));
    }

    @Test
    public void testTimeTickMinuteKeyAndSlotMatch() {
        TimeZone tz = TimeZone.getTimeZone("Asia/Taipei");
        Calendar cal = Calendar.getInstance(tz);
        cal.set(2026, Calendar.DECEMBER, 19, 18, 30, 0);
        cal.set(Calendar.MILLISECOND, 0);
        List<ScheduleCalculator.TimeSlot> slots = ScheduleCalculator.parseSlots("06:30, 18:30");

        assertEquals("20261219-1830", ScheduleCalculator.minuteKey(cal.getTimeInMillis(), tz));
        ScheduleCalculator.TimeSlot hit = ScheduleCalculator.findMatchingSlot(cal.getTimeInMillis(), slots, tz);
        assertNotNull(hit);
        assertEquals("18:30", hit.format());

        cal.set(Calendar.MINUTE, 31);
        assertNull(ScheduleCalculator.findMatchingSlot(cal.getTimeInMillis(), slots, tz));

        // 逾期時間窗（+1~+5 分鐘內）仍應命中 18:30 進行補觸發
        ScheduleCalculator.TimeSlot windowHit = ScheduleCalculator.findSlotWithinWindow(cal.getTimeInMillis(), slots, tz, 1, 5);
        assertNotNull(windowHit);
        assertEquals("18:30", windowHit.format());
        assertEquals("20261219-1830", ScheduleCalculator.slotRunKey(cal.getTimeInMillis(), windowHit, tz));
    }
}
