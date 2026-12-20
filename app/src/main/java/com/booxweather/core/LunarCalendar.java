package com.booxweather.core;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * 純演算法農曆日期（1900–2100）、二十四節氣（Meeus 視黃經）與月相計算模組（零外部依賴）。
 */
public final class LunarCalendar {

    private static final TimeZone TAIPEI_TZ = TimeZone.getTimeZone("Asia/Taipei");
    private static final TimeZone UTC_TZ = TimeZone.getTimeZone("UTC");

    private static final String[] LUNAR_MONTHS = {
            "", "正", "二", "三", "四", "五", "六", "七", "八", "九", "十", "冬", "臘"
    };

    private static final String[] LUNAR_DAYS = {
            "",
            "初一", "初二", "初三", "初四", "初五", "初六", "初七", "初八", "初九", "初十",
            "十一", "十二", "十三", "十四", "十五", "十六", "十七", "十八", "十九", "二十",
            "廿一", "廿二", "廿三", "廿四", "廿五", "廿六", "廿七", "廿八", "廿九", "三十"
    };

    // 黃經 0° 起每 15° 對應二十四節氣（0° = 春分）
    private static final String[] SOLAR_TERMS = {
            "春分", "清明", "穀雨", "立夏", "小滿", "芒種",
            "夏至", "小暑", "大暑", "立秋", "處暑", "白露",
            "秋分", "寒露", "霜降", "立冬", "小雪", "大雪",
            "冬至", "小寒", "大寒", "立春", "雨水", "驚蟄"
    };

    // 1900–2100 農曆資料壓縮表（每項 20 bits：高4位閏月大小，中12位各月大小，低4位閏月月份）
    private static final int[] LUNAR_INFO = {
            0x04bd8, 0x04ae0, 0x0a570, 0x054d5, 0x0d260, 0x0d950, 0x16554, 0x056a0, 0x09ad0, 0x055d2,
            0x04ae0, 0x0a5b6, 0x0a4d0, 0x0d250, 0x1d255, 0x0b540, 0x0d6a0, 0x0ada2, 0x095b0, 0x14977,
            0x04970, 0x0a4b0, 0x0b4b5, 0x06a50, 0x06d40, 0x1ab54, 0x02b60, 0x09570, 0x052f2, 0x04970,
            0x06566, 0x0d4a0, 0x0ea50, 0x06e95, 0x05ad0, 0x02b60, 0x186e3, 0x092e0, 0x1c8d7, 0x0c950,
            0x0d4a0, 0x1d8a6, 0x0b550, 0x056a0, 0x1a5b4, 0x025d0, 0x092d0, 0x0d2b2, 0x0a950, 0x0b557,
            0x06ca0, 0x0b550, 0x15355, 0x04da0, 0x0a5d0, 0x14573, 0x052d0, 0x0a9a8, 0x0e950, 0x06aa0,
            0x0aea6, 0x0ab50, 0x04b60, 0x0aae4, 0x0a570, 0x05260, 0x0f263, 0x0d950, 0x05b57, 0x056a0,
            0x096d0, 0x04dd5, 0x04ad0, 0x0a4d0, 0x0d4d4, 0x0d250, 0x0d558, 0x0b540, 0x0b5a0, 0x195a6,
            0x095b0, 0x049b0, 0x0a974, 0x0a4b0, 0x0b27a, 0x06a50, 0x06d40, 0x0af46, 0x0ab60, 0x09570,
            0x04af5, 0x04970, 0x064b0, 0x074a3, 0x0ea50, 0x06b58, 0x055c0, 0x0ab60, 0x096d5, 0x092e0,
            0x0c960, 0x0d954, 0x0d4a0, 0x0da50, 0x07552, 0x056a0, 0x0abb7, 0x025d0, 0x092d0, 0x0cab5,
            0x0a950, 0x0b4a0, 0x0baa4, 0x0ad50, 0x055d9, 0x04ba0, 0x0a5b0, 0x15176, 0x052b0, 0x0a930,
            0x07954, 0x06aa0, 0x0ad50, 0x05b52, 0x04b60, 0x0a6e6, 0x0a4e0, 0x0d260, 0x0ea65, 0x0d530,
            0x05aa0, 0x076a3, 0x096d0, 0x04bd7, 0x04ad0, 0x0a4d0, 0x1d0b6, 0x0d250, 0x0d520, 0x0dd45,
            0x0b5a0, 0x056d0, 0x055b2, 0x049b0, 0x0a577, 0x0a4b0, 0x0aa50, 0x1b255, 0x06d20, 0x0ada0,
            0x14b63, 0x09370, 0x049f8, 0x04970, 0x064b0, 0x168a6, 0x0ea50, 0x06b20, 0x1a6c4, 0x0aae0,
            0x0a2e0, 0x0d2e3, 0x0c960, 0x0d557, 0x0d4a0, 0x0da50, 0x05d55, 0x056a0, 0x0a6d0, 0x055d4,
            0x052d0, 0x0a9b8, 0x0a950, 0x0b4a0, 0x0b6a6, 0x0ad50, 0x055a0, 0x0aba4, 0x0a5b0, 0x052b0,
            0x0b273, 0x06930, 0x07337, 0x06aa0, 0x0ad50, 0x14b55, 0x04b60, 0x0a570, 0x054e4, 0x0d160,
            0x0e968, 0x0d520, 0x0daa0, 0x16aa6, 0x056d0, 0x04ae0, 0x0a9d4, 0x0a2d0, 0x0d150, 0x0f252,
            0x0d520
    };

    private static final double SYNODIC_MONTH = 29.53058867;
    // 2000-01-06 18:14:00 UTC in epoch millis
    private static final long REF_NEW_MOON_UTC_MILLIS = 947182440000L;

    private LunarCalendar() {}

    public static WeatherModels.LunarInfo compute(long epochMillis) {
        Calendar taipei = Calendar.getInstance(TAIPEI_TZ);
        taipei.setTimeInMillis(epochMillis);
        int year = taipei.get(Calendar.YEAR);
        int month = taipei.get(Calendar.MONTH) + 1;
        int day = taipei.get(Calendar.DAY_OF_MONTH);

        String lunarDateStr = formatLunarDate(year, month, day);
        String solarTermStr = computeSolarTermLabel(year, month, day);
        double phase = computeMoonPhase(epochMillis);
        String moonName = moonPhaseName(phase);
        return new WeatherModels.LunarInfo(lunarDateStr, solarTermStr, phase, moonName);
    }

    public static String formatLunarDate(int year, int month, int day) {
        if (year < 1900 || year > 2100) return "";
        Calendar base = Calendar.getInstance(UTC_TZ);
        base.set(1900, Calendar.JANUARY, 31, 0, 0, 0);
        base.set(Calendar.MILLISECOND, 0);

        Calendar target = Calendar.getInstance(UTC_TZ);
        target.set(year, month - 1, day, 0, 0, 0);
        target.set(Calendar.MILLISECOND, 0);

        int offset = (int) Math.round((target.getTimeInMillis() - base.getTimeInMillis()) / 86400000.0);
        if (offset < 0) return "";

        int lunarYear = 1900;
        int daysInYear;
        while (lunarYear < 2100) {
            daysInYear = lunarYearDays(lunarYear);
            if (offset < daysInYear) break;
            offset -= daysInYear;
            lunarYear++;
        }

        int leapMonth = leapMonth(lunarYear);
        boolean isLeap = false;
        int lunarMonth = 1;
        int daysInMonth;
        while (lunarMonth <= 12) {
            if (leapMonth > 0 && lunarMonth == (leapMonth + 1) && !isLeap) {
                lunarMonth--;
                isLeap = true;
                daysInMonth = leapDays(lunarYear);
            } else {
                daysInMonth = monthDays(lunarYear, lunarMonth);
            }
            if (offset < daysInMonth) break;
            offset -= daysInMonth;
            if (isLeap && lunarMonth == leapMonth) {
                isLeap = false;
            }
            lunarMonth++;
        }
        int lunarDay = offset + 1;
        if (lunarMonth < 1 || lunarMonth > 12 || lunarDay < 1 || lunarDay > 30) {
            return "";
        }
        return "農曆" + (isLeap ? "閏" : "") + LUNAR_MONTHS[lunarMonth] + "月" + LUNAR_DAYS[lunarDay];
    }

    private static int lunarYearDays(int y) {
        int sum = 348;
        int info = LUNAR_INFO[y - 1900];
        for (int i = 0x8000; i > 0x8; i >>= 1) {
            if ((info & i) != 0) sum += 1;
        }
        return sum + leapDays(y);
    }

    private static int leapMonth(int y) {
        return LUNAR_INFO[y - 1900] & 0xf;
    }

    private static int leapDays(int y) {
        if (leapMonth(y) != 0) {
            return (LUNAR_INFO[y - 1900] & 0x10000) != 0 ? 30 : 29;
        }
        return 0;
    }

    private static int monthDays(int y, int m) {
        return (LUNAR_INFO[y - 1900] & (0x10000 >> m)) != 0 ? 30 : 29;
    }

    static double solarApparentLongitude(long utcMillis) {
        double jd = utcMillis / 86400000.0 + 2440587.5;
        double t = (jd - 2451545.0) / 36525.0;
        double l0 = normalizeDeg(280.46646 + 36000.76983 * t + 0.0003032 * t * t);
        double m = Math.toRadians(normalizeDeg(357.52911 + 35999.05029 * t - 0.0001537 * t * t));
        double c = (1.914602 - 0.004817 * t - 0.000014 * t * t) * Math.sin(m)
                + (0.019993 - 0.000101 * t) * Math.sin(2.0 * m)
                + 0.000289 * Math.sin(3.0 * m);
        double trueLong = l0 + c;
        double omega = Math.toRadians(125.04 - 1934.136 * t);
        return normalizeDeg(trueLong - 0.00569 - 0.00478 * Math.sin(omega));
    }

    private static double normalizeDeg(double deg) {
        double r = deg % 360.0;
        return r < 0 ? r + 360.0 : r;
    }

    static String computeSolarTermLabel(int year, int month, int day) {
        Calendar start = Calendar.getInstance(TAIPEI_TZ);
        start.set(year, month - 1, day, 0, 0, 0);
        start.set(Calendar.MILLISECOND, 0);
        long startMs = start.getTimeInMillis();
        long endMs = startMs + 86400000L;

        int idxStart = ((int) Math.floor(solarApparentLongitude(startMs) / 15.0)) % 24;
        int idxEnd = ((int) Math.floor(solarApparentLongitude(endMs) / 15.0)) % 24;
        if (idxStart != idxEnd) {
            return "節氣：" + SOLAR_TERMS[idxEnd];
        }
        return SOLAR_TERMS[idxStart];
    }

    static double computeMoonPhase(long epochMillis) {
        double daysSince = (epochMillis - REF_NEW_MOON_UTC_MILLIS) / 86400000.0;
        double mod = daysSince % SYNODIC_MONTH;
        if (mod < 0) mod += SYNODIC_MONTH;
        return mod / SYNODIC_MONTH;
    }

    static String moonPhaseName(double phase) {
        if (phase < 0.03 || phase >= 0.97) return "朔月";
        if (phase < 0.22) return "眉月";
        if (phase < 0.28) return "上弦月";
        if (phase < 0.47) return "盈凸月";
        if (phase < 0.53) return "滿月";
        if (phase < 0.72) return "虧凸月";
        if (phase < 0.78) return "下弦月";
        return "殘月";
    }
}
