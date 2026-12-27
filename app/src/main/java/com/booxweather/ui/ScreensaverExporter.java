package com.booxweather.ui;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.media.MediaScannerConnection;
import android.os.Build;
import android.os.Environment;

import com.booxweather.core.ScreensaverRotation;
import com.booxweather.core.WeatherModels;
import com.booxweather.data.AppPreferences;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;

/**
 * 待機圖自動匯出器：
 * 1. 將看板旋轉為 1072×1448 寫入 /Pictures/BooxWeather/screensaver.png 供媒體庫選用。
 * 2. 若偵測到 BOOX 系統底層待機圖（/data/local/assets/images/standby-1..3.png）具備可寫權限，
 *    直接以硬體原生 1448×1072 方向（ro.sf.hwrotation=270 對應 180°/0°）原地覆寫，
 *    免 Root 且無需透明屏保即可讓深度休眠畫面永遠即時同步最新天氣！
 */
public final class ScreensaverExporter {

    private static final String BOOX_SYSTEM_IMAGES_DIR = "/data/local/assets/images";
    private static final String[] BOOX_STANDBY_FILES = {
            "standby-1.png",
            "standby-2.png",
            "standby-3.png"
    };

    private ScreensaverExporter() {}

    public static File exportIfPermitted(Context context, WeatherModels.DashboardSnapshot snapshot, AppPreferences prefs) {
        if (!prefs.isExportScreensaverPng()) {
            return null;
        }
        Context appCtx = context.getApplicationContext();
        boolean hasStoragePerm = Build.VERSION.SDK_INT < Build.VERSION_CODES.M
                || appCtx.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;

        Bitmap landscape = null;
        Bitmap portraitOut = null;
        Bitmap standbyOut = null;
        File exportedFile = null;
        try {
            landscape = AndroidCanvasSurface.renderToBitmap(snapshot);

            // 1. 寫入 /Pictures/BooxWeather/screensaver.png
            if (hasStoragePerm) {
                int degrees = ScreensaverRotation.resolveDegrees(
                        prefs.getScreensaverRotationMode(),
                        prefs.isReverseLandscape()
                );
                portraitOut = rotateBitmap(landscape, degrees);
                File picDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES);
                File outDir = new File(picDir, "BooxWeather");
                if (!outDir.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    outDir.mkdirs();
                }
                File outFile = new File(outDir, "screensaver.png");
                try (FileOutputStream fos = new FileOutputStream(outFile)) {
                    portraitOut.compress(Bitmap.CompressFormat.PNG, 100, fos);
                    fos.flush();
                }
                MediaScannerConnection.scanFile(
                        appCtx,
                        new String[]{outFile.getAbsolutePath()},
                        new String[]{"image/png"},
                        null
                );
                exportedFile = outFile;
            }

            // 2. 直接同步覆寫 BOOX 系統屏保 1~3（/data/local/assets/images/standby-1..3.png）
            File booxDir = new File(BOOX_SYSTEM_IMAGES_DIR);
            if (booxDir.isDirectory()) {
                int standbyDegrees = ScreensaverRotation.resolveBooxStandbyDegrees(
                        prefs.getScreensaverRotationMode(),
                        prefs.isReverseLandscape()
                );
                standbyOut = rotateBitmap(landscape, standbyDegrees);
                ByteArrayOutputStream pngBuf = new ByteArrayOutputStream(262_144);
                standbyOut.compress(Bitmap.CompressFormat.PNG, 100, pngBuf);
                byte[] pngBytes = pngBuf.toByteArray();

                for (String name : BOOX_STANDBY_FILES) {
                    File target = new File(booxDir, name);
                    if (target.isFile() && target.canWrite()) {
                        try (FileOutputStream fos = new FileOutputStream(target, false)) {
                            fos.write(pngBytes);
                            fos.flush();
                            if (exportedFile == null) {
                                exportedFile = target;
                            }
                        } catch (Exception ignored) {
                        }
                    }
                }
            }

            return exportedFile;
        } catch (Exception ignored) {
            return exportedFile;
        } finally {
            if (portraitOut != null && portraitOut != landscape && !portraitOut.isRecycled()) {
                portraitOut.recycle();
            }
            if (standbyOut != null && standbyOut != landscape && !standbyOut.isRecycled()) {
                standbyOut.recycle();
            }
            if (landscape != null && !landscape.isRecycled()) {
                landscape.recycle();
            }
        }
    }

    private static Bitmap rotateBitmap(Bitmap src, int degrees) {
        if (degrees == 0) {
            return src;
        }
        Matrix matrix = new Matrix();
        matrix.postRotate(degrees);
        return Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), matrix, true);
    }
}
