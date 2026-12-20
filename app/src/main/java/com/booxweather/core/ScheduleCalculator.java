package com.booxweather.core;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.TreeSet;

/**
 * 每日多組固定更新時段之解析、排序、去重與下一次觸發時刻計算。
 */
public final class ScheduleCalculator {

    private static final long MIN_LEAD_MILLIS = 15_000L; // 避免剛觸發數秒內重複觸發，同時允許設在 1 分鐘後的測試

    private ScheduleCalculator() {}

    public static final class TimeSlot implements Comparable<TimeSlot> {
        public final int hour;
        public final int minute;

        public TimeSlot(int hour, int minute) {
            if (hour < 0 || hour > 23 || minute < 0 || minute > 59) {
                throw new IllegalArgumentException("無效的時間格式: " + hour + ":" + minute);
            }
            this.hour = hour;
            this.minute = minute;
        }

        public int totalMinutes() {
            return hour * 60 + minute;
        }

        public String format() {
            return String.format(Locale.US, "%02d:%02d", hour, minute);
        }

        @Override
        public int compareTo(TimeSlot o) {
            return Integer.compare(this.totalMinutes(), o.totalMinutes());
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof TimeSlot)) return false;
            TimeSlot other = (TimeSlot) o;
            return hour == other.hour && minute == other.minute;
        }

        @Override
        public int hashCode() {
            return totalMinutes();
        }

        @Override
        public String toString() {
            return format();
        }
    }

    public static final class NextTrigger {
        public final long triggerAtMillis;
        public final TimeSlot slot;
        public final boolean isTomorrow;

        public NextTrigger(long triggerAtMillis, TimeSlot slot, boolean isTomorrow) {
            this.triggerAtMillis = triggerAtMillis;
            this.slot = slot;
            this.isTomorrow = isTomorrow;
        }
    }

    public static List<TimeSlot> defaultSlots() {
        List<TimeSlot> list = new ArrayList<>();
        list.add(new TimeSlot(6, 30));
        list.add(new TimeSlot(18, 30));
        return Collections.unmodifiableList(list);
    }

    /**
     * 解析逗號或空白分隔的 HH:MM 字串，自動排序、去重、忽略無效項目。
     * 若全部無效則回傳預設值（06:30, 18:30）。
     */
    public static List<TimeSlot> parseSlots(String raw) {
        TreeSet<TimeSlot> sorted = new TreeSet<>();
        if (raw != null && !raw.trim().isEmpty()) {
            String[] tokens = raw.split("[,，;；\\s]+");
            for (String token : tokens) {
                TimeSlot parsed = parseSingle(token);
                if (parsed != null) {
                    sorted.add(parsed);
                }
            }
        }
        if (sorted.isEmpty()) {
            return defaultSlots();
        }
        return Collections.unmodifiableList(new ArrayList<>(sorted));
    }

    public static TimeSlot parseSingle(String token) {
        if (token == null) return null;
        String trimmed = token.trim();
        String[] parts = trimmed.split(":");
        if (parts.length != 2) return null;
        try {
            int h = Integer.parseInt(parts[0].trim());
            int m = Integer.parseInt(parts[1].trim());
            if (h >= 0 && h <= 23 && m >= 0 && m <= 59) {
                return new TimeSlot(h, m);
            }
        } catch (NumberFormatException ignored) {
        }
        return null;
    }

    public static String serializeSlots(List<TimeSlot> slots) {
        TreeSet<TimeSlot> sorted = new TreeSet<>();
        if (slots != null) {
            sorted.addAll(slots);
        }
        if (sorted.isEmpty()) {
            sorted.addAll(defaultSlots());
        }
        StringBuilder sb = new StringBuilder();
        int idx = 0;
        for (TimeSlot slot : sorted) {
            if (idx++ > 0) sb.append(",");
            sb.append(slot.format());
        }
        return sb.toString();
    }

    public static NextTrigger computeNextTrigger(long nowMillis, List<TimeSlot> slots, TimeZone tz) {
        List<TimeSlot> valid = (slots == null || slots.isEmpty()) ? defaultSlots() : new ArrayList<>(new TreeSet<>(slots));
        TimeZone effectiveTz = (tz == null) ? TimeZone.getTimeZone("Asia/Taipei") : tz;

        Calendar base = Calendar.getInstance(effectiveTz);
        base.setTimeInMillis(nowMillis);

        for (TimeSlot slot : valid) {
            Calendar candidate = (Calendar) base.clone();
            candidate.set(Calendar.HOUR_OF_DAY, slot.hour);
            candidate.set(Calendar.MINUTE, slot.minute);
            candidate.set(Calendar.SECOND, 0);
            candidate.set(Calendar.MILLISECOND, 0);
            if (candidate.getTimeInMillis() >= nowMillis + MIN_LEAD_MILLIS) {
                return new NextTrigger(candidate.getTimeInMillis(), slot, false);
            }
        }

        // 今日時段已全數過完，排程至明日第一個時段
        TimeSlot first = valid.get(0);
        Calendar tomorrow = (Calendar) base.clone();
        tomorrow.add(Calendar.DAY_OF_MONTH, 1);
        tomorrow.set(Calendar.HOUR_OF_DAY, first.hour);
        tomorrow.set(Calendar.MINUTE, first.minute);
        tomorrow.set(Calendar.SECOND, 0);
        tomorrow.set(Calendar.MILLISECOND, 0);
        return new NextTrigger(tomorrow.getTimeInMillis(), first, true);
    }

    /**
     * 供系統 ACTION_TIME_TICK 每分鐘精準比對：回傳目前 HH:MM 對應之唯一分鐘鍵（yyyyMMdd-HHmm）。
     */
    public static String minuteKey(long nowMillis, TimeZone tz) {
        Calendar cal = Calendar.getInstance(tz == null ? TimeZone.getTimeZone("Asia/Taipei") : tz);
        cal.setTimeInMillis(nowMillis);
        return String.format(
                Locale.US,
                "%04d%02d%02d-%02d%02d",
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH),
                cal.get(Calendar.HOUR_OF_DAY),
                cal.get(Calendar.MINUTE)
        );
    }

    /**
     * 檢查目前時間是否命中任一組每日固定更新時段。
     */
    public static TimeSlot findMatchingSlot(long nowMillis, List<TimeSlot> slots, TimeZone tz) {
        return findSlotWithinWindow(nowMillis, slots, tz, 0, 0);
    }

    /**
     * 檢查目前時間是否落在任一組排程時段的前後容許時間窗內（例如 -1 分鐘至 +5 分鐘，支援逾期補觸發）。
     */
    public static TimeSlot findSlotWithinWindow(
            long nowMillis,
            List<TimeSlot> slots,
            TimeZone tz,
            int lookaheadMinutes,
            int lookbackMinutes
    ) {
        if (slots == null || slots.isEmpty()) return null;
        Calendar cal = Calendar.getInstance(tz == null ? TimeZone.getTimeZone("Asia/Taipei") : tz);
        cal.setTimeInMillis(nowMillis);
        int nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);

        for (TimeSlot s : slots) {
            int slotMin = s.totalMinutes();
            int diff = nowMin - slotMin; // >0 表示已過排程時刻幾分鐘，<0 表示提早幾分鐘
            if (diff > 720) diff -= 1440;
            if (diff < -720) diff += 1440;
            if (diff >= -lookaheadMinutes && diff <= lookbackMinutes) {
                return s;
            }
        }
        return null;
    }

    /**
     * 依命中的排程時段產生該次排程專屬鍵（yyyyMMdd-HHmm），避免同一時段在時間窗內重複觸發。
     */
    public static String slotRunKey(long nowMillis, TimeSlot slot, TimeZone tz) {
        Calendar cal = Calendar.getInstance(tz == null ? TimeZone.getTimeZone("Asia/Taipei") : tz);
        cal.setTimeInMillis(nowMillis);
        return String.format(
                Locale.US,
                "%04d%02d%02d-%02d%02d",
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH),
                slot.hour,
                slot.minute
        );
    }
}
