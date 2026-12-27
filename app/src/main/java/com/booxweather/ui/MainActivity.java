package com.booxweather.ui;

import android.Manifest;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.Toast;

import com.booxweather.core.DashboardRenderer;
import com.booxweather.core.LocationConfig;
import com.booxweather.core.LunarCalendar;
import com.booxweather.core.ScheduleCalculator;
import com.booxweather.core.WeatherModels;
import com.booxweather.data.AppPreferences;
import com.booxweather.data.LocalCacheStore;
import com.booxweather.power.AlarmScheduler;
import com.booxweather.service.WeatherSyncService;

import java.util.List;
import java.util.TimeZone;

/**
 * BOOX Poke Pro 橫式雙城市電子紙天氣看板主畫面。
 * 支援防殘影黑白全刷、定時休眠喚醒刷新、觸控右上角齒輪開啟設定頁與點擊手動同步。
 */
public final class MainActivity extends Activity {

    public static final String EXTRA_WAKE_AND_REFRESH = "extra_wake_and_refresh";
    private static final int REQ_SETTINGS = 3001;
    private static final int REQ_STORAGE = 3002;

    private AppPreferences prefs;
    private LocalCacheStore cache;
    private ImageView dashboardView;
    private View flashOverlay;
    private Bitmap currentBitmap;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private PowerManager.WakeLock screenWakeLock;
    private boolean receiverRegistered = false;
    private boolean timeTickRegistered = false;
    private long touchDownMillis = 0L;

    /**
     * 方案 A 核心：監聽 Android 系統每分鐘 :00 秒準時發送的 ACTION_TIME_TICK 廣播，
     * 完全不依賴被 BOOX 3.3.2 系統封鎖的第三方 AlarmManager，確保每天各時段 100% 準時開啟 Wi-Fi 更新。
     */
    private final BroadcastReceiver timeTickReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            checkMinuteScheduleAndSyncIfDue();
        }
    };

    private final BroadcastReceiver updateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            boolean ok = intent.getBooleanExtra(WeatherSyncService.EXTRA_SYNC_SUCCESS, false);
            String msg = intent.getStringExtra(WeatherSyncService.EXTRA_STATUS_MESSAGE);
            renderFromCache(true);
            if (!ok && msg != null && !msg.isEmpty()) {
                Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = new AppPreferences(this);
        prefs.migrateDeepSleepDefaultIfNeeded();
        cache = new LocalCacheStore(this);

        applyWindowFlags(getIntent());
        setupViews();
        requestOptionalStoragePermission();

        // 註冊下一次每日固定更新排程
        AlarmScheduler.scheduleNext(this);

        renderFromCache(false);

        // 若首次啟動尚無快取資料，立即觸發一次同步
        if (prefs.getLastSyncMillis() == 0L) {
            triggerSyncNow(false);
        }
        handleWakeAndRefreshIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        applyWindowFlags(intent);
        handleWakeAndRefreshIntent(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyOrientationAndKeepOn();
        enterImmersiveMode();
        if (!receiverRegistered) {
            registerReceiver(updateReceiver, new IntentFilter(WeatherSyncService.ACTION_DASHBOARD_UPDATED));
            receiverRegistered = true;
        }
        if (!timeTickRegistered) {
            registerReceiver(timeTickReceiver, new IntentFilter(Intent.ACTION_TIME_TICK));
            timeTickRegistered = true;
        }
        renderFromCache(false);
        checkMinuteScheduleAndSyncIfDue();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (receiverRegistered) {
            try {
                unregisterReceiver(updateReceiver);
            } catch (Exception ignored) {
            }
            receiverRegistered = false;
        }
        if (timeTickRegistered) {
            try {
                unregisterReceiver(timeTickReceiver);
            } catch (Exception ignored) {
            }
            timeTickRegistered = false;
        }
    }

    private void checkMinuteScheduleAndSyncIfDue() {
        long now = System.currentTimeMillis();
        TimeZone tz = TimeZone.getDefault();
        String curKey = ScheduleCalculator.minuteKey(now, tz);
        if (curKey.equals(prefs.getLastTriggeredMinuteKey())) {
            return;
        }

        String testKey = prefs.getTestTargetMinuteKey();
        if (!testKey.isEmpty() && curKey.equals(testKey)) {
            prefs.setTestTargetMinuteKey("");
            prefs.setLastTriggeredMinuteKey(curKey);
            prefs.appendWakeEventLog("系統 TIME_TICK 準時觸發 1 分鐘實測更新");
            Toast.makeText(this, "定時實測觸發：自動開啟 Wi-Fi 更新中…", Toast.LENGTH_SHORT).show();
            triggerSyncNow(true);
            return;
        }

        ScheduleCalculator.TimeSlot matched = ScheduleCalculator.findSlotWithinWindow(now, prefs.getScheduleSlots(), tz, 0, 5);
        if (matched != null) {
            String runKey = ScheduleCalculator.slotRunKey(now, matched, tz);
            if (!runKey.equals(prefs.getLastTriggeredMinuteKey())) {
                prefs.setLastTriggeredMinuteKey(runKey);
                prefs.appendWakeEventLog("系統 TIME_TICK 觸發更新 (" + matched.format() + ")");
                triggerSyncNow(true);
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        releaseScreenWakeLock();
        mainHandler.removeCallbacksAndMessages(null);
        if (currentBitmap != null && !currentBitmap.isRecycled()) {
            currentBitmap.recycle();
            currentBitmap = null;
        }
    }

    private void applyWindowFlags(Intent intent) {
        getWindow().addFlags(
                WindowManager.LayoutParams.FLAG_FULLSCREEN
                        | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                        | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
                        | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
        );
        applyOrientationAndKeepOn();
    }

    private void applyOrientationAndKeepOn() {
        int orient = prefs.isReverseLandscape()
                ? ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
                : ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE;
        setRequestedOrientation(orient);

        if (prefs.isKeepScreenOn()) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    private void enterImmersiveMode() {
        View decor = getWindow().getDecorView();
        decor.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        );
    }

    private void setupViews() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.WHITE);

        dashboardView = new ImageView(this);
        dashboardView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        dashboardView.setBackgroundColor(Color.WHITE);
        root.addView(dashboardView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        // 電子紙防殘影全刷覆蓋層
        flashOverlay = new View(this);
        flashOverlay.setVisibility(View.GONE);
        root.addView(flashOverlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        dashboardView.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    touchDownMillis = System.currentTimeMillis();
                    return true;
                }
                if (event.getAction() == MotionEvent.ACTION_UP) {
                    long heldMs = System.currentTimeMillis() - touchDownMillis;
                    handleTap(event.getX(), event.getY(), v.getWidth(), v.getHeight(), heldMs >= 700L);
                    return true;
                }
                return false;
            }
        });

        setContentView(root);
    }

    private void handleTap(float rawX, float rawY, int viewW, int viewH, boolean isLongPress) {
        if (viewW <= 0 || viewH <= 0) return;

        // 換算為 1448x1072 設計座標
        float designX = (rawX / viewW) * DashboardRenderer.DESIGN_WIDTH;
        float designY = (rawY / viewH) * DashboardRenderer.DESIGN_HEIGHT;

        boolean hitGear = designX >= DashboardRenderer.GEAR_BTN_LEFT
                && designX <= DashboardRenderer.GEAR_BTN_RIGHT
                && designY >= DashboardRenderer.GEAR_BTN_TOP
                && designY <= DashboardRenderer.GEAR_BTN_BOTTOM;

        if (hitGear || isLongPress) {
            openSettings();
            return;
        }

        boolean hitRefresh = designX >= DashboardRenderer.REFRESH_BTN_LEFT
                && designX <= DashboardRenderer.REFRESH_BTN_RIGHT
                && designY >= DashboardRenderer.REFRESH_BTN_TOP
                && designY <= DashboardRenderer.REFRESH_BTN_BOTTOM;

        // 若尚無任何快取資料，輕點畫面任意位置皆可立即重試同步
        if (hitRefresh || prefs.getLastSyncMillis() == 0L) {
            Toast.makeText(this, "正在更新兩地天氣…", Toast.LENGTH_SHORT).show();
            triggerSyncNow(false);
        }
    }

    private void openSettings() {
        Intent i = new Intent(this, SettingsActivity.class);
        startActivityForResult(i, REQ_SETTINGS);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_SETTINGS && resultCode == RESULT_OK) {
            applyOrientationAndKeepOn();
            AlarmScheduler.scheduleNext(this);
            boolean needSync = data != null && data.getBooleanExtra(SettingsActivity.EXTRA_NEED_SYNC, true);
            renderFromCache(false);
            // 立即依新旋轉設定從快取重新匯出滿版待機圖（不須等到下次排程即可按電源鍵測試）
            reexportScreensaverFromCacheAsync();
            if (needSync) {
                Toast.makeText(this, "設定已儲存，正在更新兩地天氣…", Toast.LENGTH_SHORT).show();
                triggerSyncNow(false);
            } else {
                Toast.makeText(this, "設定已儲存並更新待機圖", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void reexportScreensaverFromCacheAsync() {
        if (!prefs.isExportScreensaverPng() || prefs.getLastSyncMillis() == 0L) return;
        final long lastSync = prefs.getLastSyncMillis();
        final LocationConfig c1 = prefs.getCityOne();
        final LocationConfig c2 = prefs.getCityTwo();
        final int[] bat = readBattery();
        final String nextLabel = AlarmScheduler.getNextUpdateLabel(this);
        new Thread(new Runnable() {
            @Override
            public void run() {
                WeatherModels.CityWeather w1 = cache.loadCity(1, c1, lastSync);
                WeatherModels.CityWeather w2 = cache.loadCity(2, c2, lastSync);
                if (w1 == null && w2 == null) return;
                WeatherModels.DashboardSnapshot snap = new WeatherModels.DashboardSnapshot(
                        w1, w2, cache.loadAlerts(), LunarCalendar.compute(lastSync),
                        lastSync, nextLabel, bat[0], bat[1] == 1, ""
                );
                ScreensaverExporter.exportIfPermitted(MainActivity.this, snap, prefs);
            }
        }).start();
    }

    private void handleWakeAndRefreshIntent(Intent intent) {
        if (intent == null || !intent.getBooleanExtra(EXTRA_WAKE_AND_REFRESH, false)) return;
        intent.removeExtra(EXTRA_WAKE_AND_REFRESH);

        acquireTemporaryScreenWakeLock();
        renderFromCache(true);

        // 等待電子紙防殘影全刷定型約 3 秒後釋放喚醒鎖，讓 BOOX 盡快回歸深度休眠
        mainHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                releaseScreenWakeLock();
            }
        }, 3_000L);
    }

    @SuppressWarnings("deprecation")
    private void acquireTemporaryScreenWakeLock() {
        releaseScreenWakeLock();
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm != null) {
            screenWakeLock = pm.newWakeLock(
                    PowerManager.FULL_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP | PowerManager.ON_AFTER_RELEASE,
                    "BooxWeather:ScreenRefresh"
            );
            screenWakeLock.setReferenceCounted(false);
            screenWakeLock.acquire(5_000L);
        }
    }

    private void releaseScreenWakeLock() {
        try {
            if (screenWakeLock != null && screenWakeLock.isHeld()) {
                screenWakeLock.release();
            }
        } catch (Exception ignored) {
        }
        screenWakeLock = null;
    }

    private void triggerSyncNow(boolean isScheduled) {
        Intent svc = new Intent(this, WeatherSyncService.class);
        svc.putExtra(WeatherSyncService.EXTRA_IS_SCHEDULED, isScheduled);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(svc);
        } else {
            startService(svc);
        }
    }

    private void renderFromCache(final boolean withAntiGhostFlash) {
        LocationConfig c1 = prefs.getCityOne();
        LocationConfig c2 = prefs.getCityTwo();
        long lastSync = prefs.getLastSyncMillis();

        WeatherModels.CityWeather w1 = cache.loadCity(1, c1, lastSync);
        WeatherModels.CityWeather w2 = cache.loadCity(2, c2, lastSync);
        List<WeatherModels.WeatherAlert> alerts = cache.loadAlerts();
        int[] bat = readBattery();

        WeatherModels.DashboardSnapshot snapshot = new WeatherModels.DashboardSnapshot(
                w1,
                w2,
                alerts,
                LunarCalendar.compute(lastSync > 0 ? lastSync : System.currentTimeMillis()),
                lastSync,
                AlarmScheduler.getNextUpdateLabel(this),
                bat[0],
                bat[1] == 1,
                prefs.getLastStatusNotice()
        );

        final Bitmap rendered = AndroidCanvasSurface.renderToBitmap(snapshot);
        if (withAntiGhostFlash) {
            // 電子紙防殘影全刷：純黑 140ms → 純白 140ms → 顯示新圖
            flashOverlay.setBackgroundColor(Color.BLACK);
            flashOverlay.setVisibility(View.VISIBLE);
            mainHandler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    flashOverlay.setBackgroundColor(Color.WHITE);
                    mainHandler.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            flashOverlay.setVisibility(View.GONE);
                            applyBitmap(rendered);
                        }
                    }, 140L);
                }
            }, 140L);
        } else {
            applyBitmap(rendered);
        }
    }

    private void applyBitmap(Bitmap bmp) {
        Bitmap old = currentBitmap;
        currentBitmap = bmp;
        dashboardView.setImageBitmap(bmp);
        if (old != null && old != bmp && !old.isRecycled()) {
            old.recycle();
        }
    }

    private int[] readBattery() {
        Intent status = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (status == null) return new int[]{-1, 0};
        int level = status.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = status.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int pct = (level >= 0 && scale > 0) ? Math.round((level * 100f) / scale) : -1;
        int plugged = status.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
        return new int[]{pct, plugged != 0 ? 1 : 0};
    }

    private void requestOptionalStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && prefs.isExportScreensaverPng()) {
            if (checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_STORAGE);
            }
        }
    }
}
