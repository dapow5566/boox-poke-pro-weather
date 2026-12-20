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

import java.io.File;
import java.io.FileOutputStream;

/**
 * 將看板渲染並旋轉為 BOOX 原生 1072×1448 滿版待機圖，寫入 /Pictures/BooxWeather/screensaver.png 並通知系統掃描。
 */
public final class ScreensaverExporter {

    private ScreensaverExporter() {}

    public static File exportIfPermitted(Context context, WeatherModels.DashboardSnapshot snapshot, AppPreferences prefs) {
        if (!prefs.isExportScreensaverPng()) {
            return null;
        }
        Context appCtx = context.getApplicationContext();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                && appCtx.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            return null;
        }

        Bitmap landscape = null;
        Bitmap output = null;
        try {
            landscape = AndroidCanvasSurface.renderToBitmap(snapshot);
            int degrees = ScreensaverRotation.resolveDegrees(
                    prefs.getScreensaverRotationMode(),
                    prefs.isReverseLandscape()
            );
            if (degrees != 0) {
                Matrix matrix = new Matrix();
                matrix.postRotate(degrees);
                output = Bitmap.createBitmap(
                        landscape, 0, 0, landscape.getWidth(), landscape.getHeight(), matrix, true);
            } else {
                output = landscape;
            }

            File picDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES);
            File outDir = new File(picDir, "BooxWeather");
            if (!outDir.exists()) {
                //noinspection ResultOfMethodCallIgnored
                outDir.mkdirs();
            }
            File outFile = new File(outDir, "screensaver.png");
            try (FileOutputStream fos = new FileOutputStream(outFile)) {
                output.compress(Bitmap.CompressFormat.PNG, 100, fos);
                fos.flush();
            }

            // 通知 Android / BOOX 媒體庫更新縮圖與檔案快取
            MediaScannerConnection.scanFile(
                    appCtx,
                    new String[]{outFile.getAbsolutePath()},
                    new String[]{"image/png"},
                    null
            );
            return outFile;
        } catch (Exception ignored) {
            return null;
        } finally {
            if (output != null && output != landscape && !output.isRecycled()) {
                output.recycle();
            }
            if (landscape != null && !landscape.isRecycled()) {
                landscape.recycle();
            }
        }
    }
}
