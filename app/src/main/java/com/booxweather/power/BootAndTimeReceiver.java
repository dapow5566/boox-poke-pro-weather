package com.booxweather.power;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * 開機、調整系統時間、切換時區或更新 App 後自動重新註冊每日多時段排程。
 */
public final class BootAndTimeReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        AlarmScheduler.scheduleNext(context);
    }
}
