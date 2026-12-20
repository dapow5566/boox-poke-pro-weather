package com.booxweather.core;

/**
 * 待機圖匯出旋轉模式：將 1448×1072 橫向看板旋轉為 BOOX 原生 1072×1448 滿版直式待機圖。
 */
public final class ScreensaverRotation {

    public static final int MODE_AUTO = 0;       // 依橫向設定自動決定（一般橫向 +90°，反向橫向 +270°）
    public static final int MODE_CW_90 = 1;      // 固定順時針 90° (1072x1448)
    public static final int MODE_CCW_90 = 2;     // 固定逆時針 90° / 270° (1072x1448)
    public static final int MODE_NONE = 3;       // 不旋轉 (1448x1072)

    private ScreensaverRotation() {}

    public static int resolveDegrees(int mode, boolean reverseLandscape) {
        switch (mode) {
            case MODE_CW_90:
                return 90;
            case MODE_CCW_90:
                return 270;
            case MODE_NONE:
                return 0;
            case MODE_AUTO:
            default:
                return reverseLandscape ? 270 : 90;
        }
    }

    public static String labelForMode(int mode) {
        switch (mode) {
            case MODE_CW_90:
                return "固定順時針 90°（1072×1448 滿版）";
            case MODE_CCW_90:
                return "固定逆時針 90°（1072×1448 滿版）";
            case MODE_NONE:
                return "不旋轉（原尺寸 1448×1072）";
            case MODE_AUTO:
            default:
                return "自動配合橫向旋轉 90°（1072×1448 滿版・推薦）";
        }
    }

    public static String[] allLabels() {
        return new String[]{
                labelForMode(MODE_AUTO),
                labelForMode(MODE_CW_90),
                labelForMode(MODE_CCW_90),
                labelForMode(MODE_NONE)
        };
    }
}
