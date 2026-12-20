package com.booxweather.power;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import com.booxweather.core.ScheduleCalculator;
import com.booxweather.data.AppPreferences;
import com.booxweather.ui.MainActivity;

import java.util.List;
import java.util.TimeZone;

/**
 * 透過 Android 最高優先級 AlarmManager.setAlarmClock()（硬體 RTC 喚醒＋強制脫離 Doze 模式）
 * 排程每日多組固定更新時刻，並提供 60 秒喚醒測試功能。
 */
public final class AlarmScheduler {

    private static final int REQUEST_CODE_SCHEDULE = 20261;
    private static final int REQUEST_CODE_SHOW = 20262;
    private static final int REQUEST_CODE_TEST = 20263;

    private AlarmScheduler() {}

    public static ScheduleCalculator.NextTrigger scheduleNext(Context context) {
        Context appCtx = context.getApplicationContext();
        AppPreferences prefs = new AppPreferences(appCtx);
        List<ScheduleCalculator.TimeSlot> slots = prefs.getScheduleSlots();
        ScheduleCalculator.NextTrigger next = ScheduleCalculator.computeNextTrigger(
                System.currentTimeMillis(),
                slots,
                TimeZone.getDefault()
        );
        scheduleExactAlarmClock(appCtx, next.triggerAtMillis, REQUEST_CODE_SCHEDULE, false);
        return next;
    }

    /**
     * 排程一次指定秒數後的單次喚醒實測（不影響既有每日固定排程）。
     */
    public static long scheduleOneShotTestSeconds(Context context, int delaySeconds) {
        Context appCtx = context.getApplicationContext();
        long triggerAt = System.currentTimeMillis() + (delaySeconds * 1000L);
        scheduleExactAlarmClock(appCtx, triggerAt, REQUEST_CODE_TEST, true);
        return triggerAt;
    }

    private static void scheduleExactAlarmClock(Context appCtx, long triggerAtMillis, int reqCode, boolean isTest) {
        AlarmManager am = (AlarmManager) appCtx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;

        PendingIntent opPi = buildReceiverPendingIntent(appCtx, reqCode, isTest);
        am.cancel(opPi);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            PendingIntent showPi = buildShowPendingIntent(appCtx);
            AlarmManager.AlarmClockInfo info = new AlarmManager.AlarmClockInfo(triggerAtMillis, showPi);
            am.setAlarmClock(info, opPi);
        } else {
            am.setExact(AlarmManager.RTC_WAKEUP, triggerAtMillis, opPi);
        }
    }

    public static String getNextUpdateLabel(Context context) {
        AppPreferences prefs = new AppPreferences(context.getApplicationContext());
        ScheduleCalculator.NextTrigger next = ScheduleCalculator.computeNextTrigger(
                System.currentTimeMillis(),
                prefs.getScheduleSlots(),
                TimeZone.getDefault()
        );
        return (next.isTomorrow ? "明日 " : "") + next.slot.format();
    }

    private static PendingIntent buildReceiverPendingIntent(Context appCtx, int reqCode, boolean isTest) {
        Intent intent = new Intent(appCtx, UpdateAlarmReceiver.class);
        intent.setAction(isTest ? UpdateAlarmReceiver.ACTION_TEST_WAKE : UpdateAlarmReceiver.ACTION_SCHEDULED_SYNC);
        intent.putExtra(UpdateAlarmReceiver.EXTRA_IS_TEST_WAKE, isTest);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        return PendingIntent.getBroadcast(appCtx, reqCode, intent, flags);
    }

    private static PendingIntent buildShowPendingIntent(Context appCtx) {
        Intent intent = new Intent(appCtx, MainActivity.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        return PendingIntent.getActivity(appCtx, REQUEST_CODE_SHOW, intent, flags);
    }
}
