package com.booxweather.power;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.wifi.WifiManager;

/**
 * Android 6.0 (API 23) Wi-Fi 省電控制器：
 * 定時更新時自動開啟 Wi-Fi 並等待連通，完成後可自動關閉以最大化電池續航。
 */
public final class WifiController {

    private static final int CONNECT_TIMEOUT_MS = 45_000;
    private static final int POLL_INTERVAL_MS = 1_000;

    private final Context appContext;
    private WifiManager.WifiLock wifiLock;

    public WifiController(Context context) {
        this.appContext = context.getApplicationContext();
    }

    public boolean ensureWifiConnected() {
        WifiManager wm = (WifiManager) appContext.getSystemService(Context.WIFI_SERVICE);
        if (wm == null) return isNetworkConnected();

        try {
            if (wifiLock == null) {
                wifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "BooxWeather:WifiLock");
                wifiLock.setReferenceCounted(false);
            }
            if (!wifiLock.isHeld()) {
                wifiLock.acquire();
            }
            if (!wm.isWifiEnabled()) {
                wm.setWifiEnabled(true);
            }
        } catch (SecurityException ignored) {
        }

        long deadline = System.currentTimeMillis() + CONNECT_TIMEOUT_MS;
        while (System.currentTimeMillis() < deadline) {
            if (isNetworkConnected()) {
                // 等待 1.2 秒讓 DHCP / DNS 穩定
                sleepQuietly(1200L);
                return true;
            }
            sleepQuietly(POLL_INTERVAL_MS);
        }
        return isNetworkConnected();
    }

    public boolean isNetworkConnected() {
        ConnectivityManager cm = (ConnectivityManager) appContext.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;
        NetworkInfo info = cm.getActiveNetworkInfo();
        return info != null && info.isConnected();
    }

    public void releaseAndMaybeTurnOff(boolean turnOffWifi) {
        WifiManager wm = (WifiManager) appContext.getSystemService(Context.WIFI_SERVICE);
        try {
            if (wifiLock != null && wifiLock.isHeld()) {
                wifiLock.release();
            }
        } catch (Exception ignored) {
        }
        if (turnOffWifi && wm != null) {
            try {
                wm.setWifiEnabled(false);
            } catch (SecurityException ignored) {
            }
        }
    }

    private static void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
