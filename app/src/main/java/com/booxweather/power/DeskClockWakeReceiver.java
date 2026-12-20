package com.booxweather.power;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import com.booxweather.core.ScheduleCalculator;
import com.booxweather.data.AppPreferences;
import com.booxweather.service.WeatherSyncService;

import java.util.Collections;
import java.util.TimeZone;

/**
 * 接收文石系統鬧鐘喚醒時發出的 NEXT_ALARM_CLOCK_CHANGED / com.onyx.action.PM_WAKE_UP 廣播：
 * 當 CPU 從純電池 [standby] 硬體喚醒且命中排程（或 2 分鐘測試時刻）時，立即啟動 WeatherSyncService 同步兩地天氣。
 */
public final class DeskClockWakeReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;

        AppPreferences prefs = new AppPreferences(context);
        long now = System.currentTimeMillis();
        TimeZone tz = TimeZone.getDefault();

        // 1. 檢查是否命中「2 分鐘無聲鬧鐘硬體喚醒實測」
        String testTarget = prefs.getTestTargetMinuteKey();
        if (!testTarget.isEmpty()) {
            ScheduleCalculator.TimeSlot testSlot = parseSlotFromMinuteKey(testTarget);
            if (testSlot != null) {
                ScheduleCalculator.TimeSlot hitTest = ScheduleCalculator.findSlotWithinWindow(
                        now, Collections.singletonList(testSlot), tz, 1, 3);
                if (hitTest != null && !testTarget.equals(prefs.getLastTriggeredMinuteKey())) {
                    prefs.setTestTargetMinuteKey("");
                    prefs.setLastTriggeredMinuteKey(testTarget);
                    prefs.appendWakeEventLog("系統鬧鐘硬體喚醒成功 (" + intent.getAction() + ")");
                    startSync(context, true, OnyxDeskClockBridge.ALARM_LABEL_TEST);
                    return;
                }
            }
        }

        // 2. 檢查是否命中任一組每日固定更新時刻（允許 -1 至 +5 分鐘誤差補觸發）
        ScheduleCalculator.TimeSlot matched = ScheduleCalculator.findSlotWithinWindow(
                now, prefs.getScheduleSlots(), tz, 1, 5);
        if (matched != null) {
            String runKey = ScheduleCalculator.slotRunKey(now, matched, tz);
            if (!runKey.equals(prefs.getLastTriggeredMinuteKey())) {
                prefs.setLastTriggeredMinuteKey(runKey);
                prefs.appendWakeEventLog("系統鬧鐘硬體喚醒觸發 (" + matched.format() + ")");
                startSync(context, true, OnyxDeskClockBridge.labelForSlot(matched));
            }
        }
    }

    private static ScheduleCalculator.TimeSlot parseSlotFromMinuteKey(String key) {
        // yyyyMMdd-HHmm
        if (key == null || key.length() != 13 || key.charAt(8) != '-') return null;
        try {
            int h = Integer.parseInt(key.substring(9, 11));
            int m = Integer.parseInt(key.substring(11, 13));
            return new ScheduleCalculator.TimeSlot(h, m);
        } catch (Exception e) {
            return null;
        }
    }

    private static void startSync(Context context, boolean dismissDeskClock, String alarmLabel) {
        Intent svc = new Intent(context, WeatherSyncService.class);
        svc.putExtra(WeatherSyncService.EXTRA_IS_SCHEDULED, true);
        svc.putExtra(WeatherSyncService.EXTRA_DISMISS_DESKCLOCK, dismissDeskClock);
        svc.putExtra(WeatherSyncService.EXTRA_DESKCLOCK_LABEL, alarmLabel);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(svc);
        } else {
            context.startService(svc);
        }
    }
}
