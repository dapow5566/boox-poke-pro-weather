package com.booxweather.power;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.PowerManager;

import com.booxweather.data.AppPreferences;
import com.booxweather.service.WeatherSyncService;

/**
 * 接收 AlarmManager.setAlarmClock() 喚醒事件：
 * 以靜態 WakeLock 安全持鎖移交至 WeatherSyncService（避免 startService 非同步啟動前 CPU 再次休眠）。
 */
public final class UpdateAlarmReceiver extends BroadcastReceiver {

    public static final String ACTION_SCHEDULED_SYNC = "com.booxweather.ACTION_SCHEDULED_SYNC";
    public static final String ACTION_TEST_WAKE = "com.booxweather.ACTION_TEST_WAKE";
    public static final String EXTRA_IS_TEST_WAKE = "extra_is_test_wake";

    private static final Object LOCK_GUARD = new Object();
    private static PowerManager.WakeLock handoffWakeLock;

    @SuppressWarnings("deprecation")
    public static void acquireHandoffLock(Context context) {
        synchronized (LOCK_GUARD) {
            PowerManager pm = (PowerManager) context.getApplicationContext().getSystemService(Context.POWER_SERVICE);
            if (pm == null) return;
            if (handoffWakeLock == null) {
                // 使用 PARTIAL_WAKE_LOCK 確保 CPU 在服務接手前絕不休眠
                handoffWakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "BooxWeather:AlarmHandoff");
                handoffWakeLock.setReferenceCounted(false);
            }
            handoffWakeLock.acquire(60_000L);
        }
    }

    public static void releaseHandoffLock() {
        synchronized (LOCK_GUARD) {
            if (handoffWakeLock != null && handoffWakeLock.isHeld()) {
                try {
                    handoffWakeLock.release();
                } catch (Exception ignored) {
                }
            }
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        // 立刻持有跨元件 WakeLock，直到 WeatherSyncService 真正啟動並接手後才釋放
        acquireHandoffLock(context);

        boolean isTest = intent != null && intent.getBooleanExtra(EXTRA_IS_TEST_WAKE, false);
        new AppPreferences(context).appendWakeEventLog(isTest ? "收到 60 秒測試鬧鐘喚醒" : "收到每日排程鬧鐘喚醒");

        // 每次喚醒立即排妥下一輪正式排程
        AlarmScheduler.scheduleNext(context);

        Intent svc = new Intent(context, WeatherSyncService.class);
        svc.putExtra(WeatherSyncService.EXTRA_IS_SCHEDULED, true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(svc);
        } else {
            context.startService(svc);
        }
    }
}
