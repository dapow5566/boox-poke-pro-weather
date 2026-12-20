package com.booxweather.power;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.AlarmClock;
import android.widget.Toast;

import com.booxweather.core.ScheduleCalculator;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * 透過標準 Android AlarmClock Intent 橋接文石系統白名單內建時鐘（com.onyx.deskclock）：
 * 採佇列逐筆間隔寫入（每筆間隔 850ms），避免同時連續 startActivity 導致 HandleApiCalls 吞掉後續時段。
 */
public final class OnyxDeskClockBridge {

    public static final String ONYX_DESKCLOCK_PKG = "com.onyx.deskclock";
    public static final String ALARM_LABEL_PREFIX = "BooxWeather";
    public static final String ALARM_LABEL_TEST = "BooxWeather Test";

    private static final long STEP_DELAY_MS = 850L;
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private OnyxDeskClockBridge() {}

    public static String labelForSlot(ScheduleCalculator.TimeSlot slot) {
        return ALARM_LABEL_PREFIX + " " + slot.format();
    }

    /**
     * 為指定的單一時段在 BOOX 內建時鐘建立每日重複的無聲喚醒鬧鐘。
     */
    public static boolean registerDailySilentAlarm(Context context, ScheduleCalculator.TimeSlot slot) {
        try {
            ArrayList<Integer> everyDay = new ArrayList<>(Arrays.asList(
                    Calendar.SUNDAY,
                    Calendar.MONDAY,
                    Calendar.TUESDAY,
                    Calendar.WEDNESDAY,
                    Calendar.THURSDAY,
                    Calendar.FRIDAY,
                    Calendar.SATURDAY
            ));
            Intent intent = new Intent(AlarmClock.ACTION_SET_ALARM);
            intent.setPackage(ONYX_DESKCLOCK_PKG);
            intent.putExtra(AlarmClock.EXTRA_HOUR, slot.hour);
            intent.putExtra(AlarmClock.EXTRA_MINUTES, slot.minute);
            intent.putExtra(AlarmClock.EXTRA_DAYS, everyDay);
            intent.putExtra(AlarmClock.EXTRA_MESSAGE, labelForSlot(slot));
            intent.putExtra(AlarmClock.EXTRA_RINGTONE, AlarmClock.VALUE_RINGTONE_SILENT);
            intent.putExtra(AlarmClock.EXTRA_VIBRATE, false);
            intent.putExtra(AlarmClock.EXTRA_SKIP_UI, true);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.getApplicationContext().startActivity(intent);
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    /**
     * 建立單次 2 分鐘後的無聲硬體喚醒測試鬧鐘。
     */
    public static boolean registerOneShotSilentTestAlarm(Context context, int hour, int minute) {
        try {
            Intent intent = new Intent(AlarmClock.ACTION_SET_ALARM);
            intent.setPackage(ONYX_DESKCLOCK_PKG);
            intent.putExtra(AlarmClock.EXTRA_HOUR, hour);
            intent.putExtra(AlarmClock.EXTRA_MINUTES, minute);
            intent.putExtra(AlarmClock.EXTRA_MESSAGE, ALARM_LABEL_TEST);
            intent.putExtra(AlarmClock.EXTRA_RINGTONE, AlarmClock.VALUE_RINGTONE_SILENT);
            intent.putExtra(AlarmClock.EXTRA_VIBRATE, false);
            intent.putExtra(AlarmClock.EXTRA_SKIP_UI, true);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.getApplicationContext().startActivity(intent);
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    /**
     * 佇列逐筆寫入所有設定的每日更新時段（每筆間隔 850ms，確保每組時段完整寫入不遺漏）。
     */
    public static void syncAllDailyAlarmsSequential(Context context, List<ScheduleCalculator.TimeSlot> slots) {
        if (slots == null || slots.isEmpty()) return;
        final Context appCtx = context.getApplicationContext();
        final List<ScheduleCalculator.TimeSlot> copy = new ArrayList<>(slots);

        // 先清除可能尚未跑完的舊佇列
        MAIN_HANDLER.removeCallbacksAndMessages(null);

        final StringBuilder summary = new StringBuilder();
        for (int i = 0; i < copy.size(); i++) {
            final int index = i;
            final ScheduleCalculator.TimeSlot slot = copy.get(i);
            if (i > 0) summary.append(", ");
            summary.append(slot.format());

            MAIN_HANDLER.postDelayed(new Runnable() {
                @Override
                public void run() {
                    registerDailySilentAlarm(appCtx, slot);
                    if (index == copy.size() - 1) {
                        MAIN_HANDLER.postDelayed(new Runnable() {
                            @Override
                            public void run() {
                                Toast.makeText(
                                        appCtx,
                                        String.format(Locale.US, "已寫入 %d 組無聲系統鬧鐘：%s", copy.size(), summary.toString()),
                                        Toast.LENGTH_LONG
                                ).show();
                            }
                        }, 400L);
                    }
                }
            }, i * STEP_DELAY_MS);
        }
    }

    /**
     * 天氣同步完成後，自動關閉響鈴中的無聲 BooxWeather 鬧鐘。
     */
    public static void dismissWeatherAlarm(Context context, String alarmLabel) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return;
        Context appCtx = context.getApplicationContext();
        String targetLabel = (alarmLabel != null && !alarmLabel.isEmpty()) ? alarmLabel : ALARM_LABEL_PREFIX;
        try {
            Intent intent = new Intent(AlarmClock.ACTION_DISMISS_ALARM);
            intent.setPackage(ONYX_DESKCLOCK_PKG);
            intent.putExtra(AlarmClock.EXTRA_ALARM_SEARCH_MODE, AlarmClock.ALARM_SEARCH_MODE_LABEL);
            intent.putExtra(AlarmClock.EXTRA_MESSAGE, targetLabel);
            intent.putExtra(AlarmClock.EXTRA_SKIP_UI, true);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            appCtx.startActivity(intent);
        } catch (Exception ignored) {
        }
    }

    /**
     * 開啟 BOOX 內建時鐘讓使用者隨時查看／刪除舊鬧鐘。
     */
    public static void openSystemDeskClock(Context context) {
        try {
            Intent intent = context.getPackageManager().getLaunchIntentForPackage(ONYX_DESKCLOCK_PKG);
            if (intent == null) {
                intent = new Intent();
                intent.setClassName(ONYX_DESKCLOCK_PKG, "com.onyx.deskclock.deskclock.DeskClock");
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (Exception ignored) {
        }
    }
}
