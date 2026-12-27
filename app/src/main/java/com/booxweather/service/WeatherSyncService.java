package com.booxweather.service;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

import com.booxweather.R;
import com.booxweather.core.LocationConfig;
import com.booxweather.core.LunarCalendar;
import com.booxweather.core.OpenMeteoParser;
import com.booxweather.core.WeatherModels;
import com.booxweather.data.AppPreferences;
import com.booxweather.data.LocalCacheStore;
import com.booxweather.net.Tls12HttpClient;
import com.booxweather.power.AlarmScheduler;
import com.booxweather.power.OnyxDeskClockBridge;
import com.booxweather.power.UpdateAlarmReceiver;
import com.booxweather.power.WifiController;
import com.booxweather.ui.MainActivity;
import com.booxweather.ui.ScreensaverExporter;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 背景天氣同步服務：
 * 喚醒 Wi-Fi → 抓取兩地 Open-Meteo 天氣與空品 ＋ NCDR 警特報 → 寫入快取與待機圖 → 省電關閉 Wi-Fi → 喚醒畫面全刷。
 */
public final class WeatherSyncService extends Service {

    public static final String EXTRA_IS_SCHEDULED = "extra_is_scheduled";
    public static final String EXTRA_DISMISS_DESKCLOCK = "extra_dismiss_deskclock";
    public static final String EXTRA_DESKCLOCK_LABEL = "extra_deskclock_label";
    public static final String ACTION_DASHBOARD_UPDATED = "com.booxweather.ACTION_DASHBOARD_UPDATED";
    public static final String EXTRA_SYNC_SUCCESS = "extra_sync_success";
    public static final String EXTRA_STATUS_MESSAGE = "extra_status_message";

    private static final String CHANNEL_ID = "boox_weather_sync";
    private static final int NOTIF_ID = 1001;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final AtomicBoolean running = new AtomicBoolean(false);

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        final boolean isScheduled = intent != null && intent.getBooleanExtra(EXTRA_IS_SCHEDULED, false);
        final boolean dismissDeskClock = intent != null && intent.getBooleanExtra(EXTRA_DISMISS_DESKCLOCK, false);
        final String deskClockLabel = intent != null ? intent.getStringExtra(EXTRA_DESKCLOCK_LABEL) : null;
        startForeground(NOTIF_ID, buildNotification());

        if (!running.compareAndSet(false, true)) {
            return START_NOT_STICKY;
        }

        executor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    performSync(isScheduled, dismissDeskClock, deskClockLabel);
                } finally {
                    running.set(false);
                    stopForeground(true);
                    stopSelf(startId);
                }
            }
        });
        return START_NOT_STICKY;
    }

    private void performSync(boolean isScheduled, boolean dismissDeskClock, String deskClockLabel) {
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        PowerManager.WakeLock cpuLock = null;
        if (pm != null) {
            cpuLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "BooxWeather:SyncCpu");
            cpuLock.setReferenceCounted(false);
            cpuLock.acquire(120_000L);
        }
        // 已成功接手 CPU 鎖，安全釋放 Receiver 移交鎖
        UpdateAlarmReceiver.releaseHandoffLock();

        AppPreferences prefs = new AppPreferences(this);
        LocalCacheStore cache = new LocalCacheStore(this);
        WifiController wifi = new WifiController(this);

        // 網路抓取完成後立即關閉 Wi-Fi，不等離線 PNG 匯出，並儘早關閉無聲鬧鐘避免 DeskClock 空轉
        boolean shouldTurnOffWifi = prefs.isAutoToggleWifi();
        boolean wifiReleased = false;
        boolean success = false;
        String statusNotice = "";

        try {
            boolean connected = wifi.ensureWifiConnected();
            if (!connected) {
                statusNotice = "Wi-Fi 連線逾時，保留前次資料";
                prefs.setLastStatusNotice(statusNotice);
            } else {
                Tls12HttpClient http = new Tls12HttpClient(this);
                LocationConfig city1 = prefs.getCityOne();
                LocationConfig city2 = prefs.getCityTwo();
                long now = System.currentTimeMillis();

                String[] raw1 = http.fetchCityRawJson(city1);
                String[] raw2 = http.fetchCityRawJson(city2);

                // 先驗證可正常解析才覆蓋快取，並立即儲存與廣播讓兩地天氣秒速呈現
                WeatherModels.CityWeather w1 = OpenMeteoParser.parse(city1, raw1[0], raw1[1], now);
                WeatherModels.CityWeather w2 = OpenMeteoParser.parse(city2, raw2[0], raw2[1], now);

                cache.saveCityRaw(1, raw1[0], raw1[1]);
                cache.saveCityRaw(2, raw2[0], raw2[1]);
                prefs.setLastSyncMillis(now);
                prefs.setLastStatusNotice("");
                success = true;

                // 立即先通知前景更新主天氣（不等 NCDR）
                sendUpdateBroadcast(true, "");

                // 再以短逾時補抓 NCDR 台灣警特報
                List<String> keywords = new ArrayList<>();
                keywords.addAll(city1.alertKeywords);
                keywords.addAll(city2.alertKeywords);
                List<WeatherModels.WeatherAlert> alerts = http.fetchNcdrAlerts(keywords, now);
                cache.saveAlerts(alerts);

                // 所有網路請求已完成：立刻關閉 Wi-Fi 再進行離線 PNG 壓縮匯出，節省無線電耗電
                wifi.releaseAndMaybeTurnOff(shouldTurnOffWifi);
                wifiReleased = true;

                // 選配：輸出待機圖檔供舊版 BOOX 待機畫面使用
                if (prefs.isExportScreensaverPng()) {
                    exportScreensaverPng(w1, w2, alerts, now, prefs);
                }
            }
        } catch (Exception e) {
            SimpleDateFormat hm = new SimpleDateFormat("HH:mm", Locale.US);
            hm.setTimeZone(TimeZone.getTimeZone("Asia/Taipei"));
            String cause = e.getClass().getSimpleName() + (e.getMessage() != null ? (": " + e.getMessage()) : "");
            statusNotice = "連線失敗(" + hm.format(new Date()) + ") " + cause + " [" + Tls12HttpClient.getSslDiagnosticSummary() + "]";
            prefs.setLastStatusNotice(statusNotice);
        } finally {
            if (!wifiReleased) {
                wifi.releaseAndMaybeTurnOff(shouldTurnOffWifi);
            }
            AlarmScheduler.scheduleNext(this);

            // 最終同步廣播（含 NCDR 警特報或錯誤診斷訊息）
            sendUpdateBroadcast(success, statusNotice);

            // 若由系統無聲鬧鐘喚醒，同步完成後立即關閉無聲鬧鐘並切回全螢幕天氣看板
            if (dismissDeskClock) {
                OnyxDeskClockBridge.dismissWeatherAlarm(this, deskClockLabel);
                try {
                    Thread.sleep(300L);
                } catch (InterruptedException ignored) {
                }
            }

            // 若為定時排程觸發，強制點亮螢幕並喚醒 MainActivity 執行電子紙全刷再回歸待機
            if (isScheduled) {
                prefs.appendWakeEventLog(success ? "定時同步成功並全刷看板畫面" : ("定時同步異常: " + statusNotice));
                wakeScreenBriefly(pm);
                Intent wakeUi = new Intent(this, MainActivity.class);
                wakeUi.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                wakeUi.putExtra(MainActivity.EXTRA_WAKE_AND_REFRESH, true);
                startActivity(wakeUi);
            }

            if (cpuLock != null && cpuLock.isHeld()) {
                cpuLock.release();
            }
        }
    }

    @SuppressWarnings("deprecation")
    private void wakeScreenBriefly(PowerManager pm) {
        if (pm == null) return;
        try {
            PowerManager.WakeLock screenLock = pm.newWakeLock(
                    PowerManager.FULL_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP | PowerManager.ON_AFTER_RELEASE,
                    "BooxWeather:ScreenTurnOn"
            );
            screenLock.acquire(10_000L);
            screenLock.release();
        } catch (Exception ignored) {
        }
    }

    private void sendUpdateBroadcast(boolean success, String statusNotice) {
        Intent broadcast = new Intent(ACTION_DASHBOARD_UPDATED);
        broadcast.setPackage(getPackageName());
        broadcast.putExtra(EXTRA_SYNC_SUCCESS, success);
        broadcast.putExtra(EXTRA_STATUS_MESSAGE, statusNotice);
        sendBroadcast(broadcast);
    }

    private void exportScreensaverPng(
            WeatherModels.CityWeather w1,
            WeatherModels.CityWeather w2,
            List<WeatherModels.WeatherAlert> alerts,
            long now,
            AppPreferences prefs
    ) {
        int[] bat = readBatteryStatus();
        WeatherModels.DashboardSnapshot snapshot = new WeatherModels.DashboardSnapshot(
                w1,
                w2,
                alerts,
                LunarCalendar.compute(now),
                now,
                AlarmScheduler.getNextUpdateLabel(this),
                bat[0],
                bat[1] == 1,
                ""
        );
        ScreensaverExporter.exportIfPermitted(this, snapshot, prefs);
    }

    private int[] readBatteryStatus() {
        Intent status = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (status == null) return new int[]{-1, 0};
        int level = status.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = status.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int pct = (level >= 0 && scale > 0) ? Math.round((level * 100f) / scale) : -1;
        int plugged = status.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
        return new int[]{pct, plugged != 0 ? 1 : 0};
    }

    private Notification buildNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm != null) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.notif_channel_name),
                    NotificationManager.IMPORTANCE_LOW
            );
            nm.createNotificationChannel(ch);
            return new Notification.Builder(this, CHANNEL_ID)
                    .setContentTitle(getString(R.string.app_name))
                    .setContentText(getString(R.string.notif_syncing))
                    .setSmallIcon(android.R.drawable.ic_popup_sync)
                    .build();
        }
        return new Notification.Builder(this)
                .setContentTitle(getString(R.string.app_name))
                .setContentText(getString(R.string.notif_syncing))
                .setSmallIcon(android.R.drawable.ic_popup_sync)
                .build();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}
