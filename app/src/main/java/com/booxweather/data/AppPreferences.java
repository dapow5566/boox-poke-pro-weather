package com.booxweather.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.booxweather.core.LocationConfig;
import com.booxweather.core.ScheduleCalculator;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;

/**
 * 儲存於本機的看板設定：兩地資訊、多組每日更新時段、省電與顯示選項。
 */
public final class AppPreferences {

    private static final String PREFS_NAME = "boox_weather_prefs";

    private static final String KEY_CITY_ONE = "city_one_json";
    private static final String KEY_CITY_TWO = "city_two_json";
    private static final String KEY_SCHEDULE_SLOTS = "schedule_slots";
    private static final String KEY_AUTO_TOGGLE_WIFI = "auto_toggle_wifi";
    private static final String KEY_KEEP_SCREEN_ON = "keep_screen_on";
    private static final String KEY_REVERSE_LANDSCAPE = "reverse_landscape";
    private static final String KEY_EXPORT_SCREENSAVER = "export_screensaver_png";
    private static final String KEY_SCREENSAVER_ROTATION = "screensaver_rotation_mode";
    private static final String KEY_LAST_SYNC_MILLIS = "last_sync_millis";
    private static final String KEY_LAST_STATUS_NOTICE = "last_status_notice";
    private static final String KEY_WAKE_LOG = "wake_event_log";
    private static final String KEY_LAST_TRIGGERED_MINUTE = "last_triggered_minute_key";
    private static final String KEY_TEST_TARGET_MINUTE = "test_target_minute_key";
    private static final String KEY_MIGRATED_DEEP_SLEEP_V110 = "migrated_deep_sleep_v110";

    private final SharedPreferences prefs;

    public AppPreferences(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public LocationConfig getCityOne() {
        return readLocation(KEY_CITY_ONE, LocationConfig.defaultCityOne());
    }

    public LocationConfig getCityTwo() {
        return readLocation(KEY_CITY_TWO, LocationConfig.defaultCityTwo());
    }

    public void setCityOne(LocationConfig loc) {
        writeLocation(KEY_CITY_ONE, loc);
    }

    public void setCityTwo(LocationConfig loc) {
        writeLocation(KEY_CITY_TWO, loc);
    }

    private LocationConfig readLocation(String key, LocationConfig fallback) {
        String raw = prefs.getString(key, null);
        if (raw == null || raw.isEmpty()) return fallback;
        try {
            return LocationConfig.fromJson(new JSONObject(raw), fallback);
        } catch (JSONException e) {
            return fallback;
        }
    }

    private void writeLocation(String key, LocationConfig loc) {
        try {
            prefs.edit().putString(key, loc.toJson().toString()).apply();
        } catch (JSONException ignored) {
        }
    }

    public List<ScheduleCalculator.TimeSlot> getScheduleSlots() {
        String raw = prefs.getString(KEY_SCHEDULE_SLOTS, "06:30,18:30");
        return ScheduleCalculator.parseSlots(raw);
    }

    public void setScheduleSlots(List<ScheduleCalculator.TimeSlot> slots) {
        prefs.edit().putString(KEY_SCHEDULE_SLOTS, ScheduleCalculator.serializeSlots(slots)).apply();
    }

    public boolean isAutoToggleWifi() {
        return prefs.getBoolean(KEY_AUTO_TOGGLE_WIFI, true);
    }

    public void setAutoToggleWifi(boolean enabled) {
        prefs.edit().putBoolean(KEY_AUTO_TOGGLE_WIFI, enabled).apply();
    }

    public boolean isKeepScreenOn() {
        // 已採用 BOOX 系統無聲鬧鐘硬體喚醒，預設關閉防休眠以允許進入真正的深度休眠（極致省電）
        return prefs.getBoolean(KEY_KEEP_SCREEN_ON, false);
    }

    /**
     * 一次性升級遷移（v1.0.10）：將舊版遺留的「前景常駐防休眠」改為預設關閉，釋放深度休眠省電能力。
     */
    public void migrateDeepSleepDefaultIfNeeded() {
        if (!prefs.getBoolean(KEY_MIGRATED_DEEP_SLEEP_V110, false)) {
            prefs.edit()
                    .putBoolean(KEY_KEEP_SCREEN_ON, false)
                    .putBoolean(KEY_MIGRATED_DEEP_SLEEP_V110, true)
                    .apply();
        }
    }

    public void setKeepScreenOn(boolean enabled) {
        prefs.edit().putBoolean(KEY_KEEP_SCREEN_ON, enabled).apply();
    }

    public boolean isReverseLandscape() {
        return prefs.getBoolean(KEY_REVERSE_LANDSCAPE, false);
    }

    public void setReverseLandscape(boolean enabled) {
        prefs.edit().putBoolean(KEY_REVERSE_LANDSCAPE, enabled).apply();
    }

    public boolean isExportScreensaverPng() {
        return prefs.getBoolean(KEY_EXPORT_SCREENSAVER, true);
    }

    public void setExportScreensaverPng(boolean enabled) {
        prefs.edit().putBoolean(KEY_EXPORT_SCREENSAVER, enabled).apply();
    }

    public int getScreensaverRotationMode() {
        return prefs.getInt(KEY_SCREENSAVER_ROTATION, com.booxweather.core.ScreensaverRotation.MODE_AUTO);
    }

    public void setScreensaverRotationMode(int mode) {
        prefs.edit().putInt(KEY_SCREENSAVER_ROTATION, mode).apply();
    }

    public long getLastSyncMillis() {
        return prefs.getLong(KEY_LAST_SYNC_MILLIS, 0L);
    }

    public void setLastSyncMillis(long millis) {
        prefs.edit().putLong(KEY_LAST_SYNC_MILLIS, millis).apply();
    }

    public String getLastStatusNotice() {
        return prefs.getString(KEY_LAST_STATUS_NOTICE, "");
    }

    public void setLastStatusNotice(String notice) {
        prefs.edit().putString(KEY_LAST_STATUS_NOTICE, notice == null ? "" : notice).apply();
    }

    public String getLastTriggeredMinuteKey() {
        return prefs.getString(KEY_LAST_TRIGGERED_MINUTE, "");
    }

    public void setLastTriggeredMinuteKey(String key) {
        prefs.edit().putString(KEY_LAST_TRIGGERED_MINUTE, key == null ? "" : key).apply();
    }

    public String getTestTargetMinuteKey() {
        return prefs.getString(KEY_TEST_TARGET_MINUTE, "");
    }

    public void setTestTargetMinuteKey(String key) {
        prefs.edit().putString(KEY_TEST_TARGET_MINUTE, key == null ? "" : key).apply();
    }

    public String getWakeEventLog() {
        return prefs.getString(KEY_WAKE_LOG, "尚無定時喚醒紀錄");
    }

    public void appendWakeEventLog(String entry) {
        java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("MM/dd HH:mm:ss", java.util.Locale.US);
        fmt.setTimeZone(java.util.TimeZone.getTimeZone("Asia/Taipei"));
        String line = "[" + fmt.format(new java.util.Date()) + "] " + entry;
        String prev = prefs.getString(KEY_WAKE_LOG, "");
        String[] lines = prev.isEmpty() ? new String[0] : prev.split("\n");
        StringBuilder sb = new StringBuilder(line);
        int keep = Math.min(lines.length, 4);
        for (int i = 0; i < keep; i++) {
            sb.append('\n').append(lines[i]);
        }
        prefs.edit().putString(KEY_WAKE_LOG, sb.toString()).apply();
    }
}
