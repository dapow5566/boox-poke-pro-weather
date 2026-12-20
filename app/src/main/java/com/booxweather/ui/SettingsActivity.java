package com.booxweather.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;

import com.booxweather.core.GeocodingParser;
import com.booxweather.core.LocationConfig;
import com.booxweather.core.ScheduleCalculator;
import com.booxweather.core.ScreensaverRotation;
import com.booxweather.core.TaiwanLocationsCatalog;
import com.booxweather.data.AppPreferences;
import com.booxweather.net.Tls12HttpClient;
import com.booxweather.power.AlarmScheduler;
import com.booxweather.power.OnyxDeskClockBridge;
import com.booxweather.power.WifiController;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 專為 BOOX Poke Pro 6 吋黑白電子紙設計的橫式雙欄高對比設定頁。
 * 支援：
 *  1. 兩地任意更換（離線台灣常用行政區選單、Open-Meteo 線上搜尋國內外任意地點、手動編輯與左右互換）
 *  2. 多組每日更新時段編輯（視覺化清單、24 小時 TimePicker 新增/修改/刪除、常用範本一鍵套用）
 *  3. Wi-Fi 省電自動開關、插電常亮、橫向 180° 翻轉與電池最佳化設定
 */
public final class SettingsActivity extends Activity {

    public static final String EXTRA_NEED_SYNC = "extra_need_sync";

    private AppPreferences prefs;
    private LocationConfig draftCityOne;
    private LocationConfig draftCityTwo;
    private final TreeSet<ScheduleCalculator.TimeSlot> draftSlots = new TreeSet<>();

    private TextView cityOneSummary;
    private TextView cityTwoSummary;
    private LinearLayout slotsContainer;

    private CheckBox cbAutoWifi;
    private CheckBox cbKeepScreenOn;
    private CheckBox cbReverseLandscape;
    private CheckBox cbExportScreensaver;
    private Button btnScreensaverRotation;
    private int draftScreensaverRotationMode;

    private final ExecutorService bgExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new AppPreferences(this);

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        setRequestedOrientation(prefs.isReverseLandscape()
                ? ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
                : ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);

        draftCityOne = prefs.getCityOne();
        draftCityTwo = prefs.getCityTwo();
        draftSlots.clear();
        draftSlots.addAll(prefs.getScheduleSlots());
        draftScreensaverRotationMode = prefs.getScreensaverRotationMode();

        buildUi();
        refreshCitySummaries();
        rebuildSlotsList();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        bgExecutor.shutdownNow();
    }

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private GradientDrawable cardBg(int fillColor, int strokeColor, int strokeDp, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setStroke(dp(strokeDp), strokeColor);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private Button makeBtn(String text, boolean primary) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        b.setTypeface(null, Typeface.BOLD);
        b.setPadding(dp(12), dp(6), dp(12), dp(6));
        b.setMinimumHeight(dp(36));
        b.setMinHeight(dp(36));
        if (primary) {
            b.setTextColor(Color.WHITE);
            b.setBackground(cardBg(Color.BLACK, Color.BLACK, 1, 6));
        } else {
            b.setTextColor(Color.BLACK);
            b.setBackground(cardBg(Color.WHITE, Color.BLACK, 1, 6));
        }
        return b;
    }

    private TextView makeSectionHeader(String title) {
        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextColor(Color.WHITE);
        tv.setBackgroundColor(Color.BLACK);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tv.setPadding(dp(12), dp(7), dp(12), dp(7));
        return tv;
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);
        root.setPadding(dp(14), dp(10), dp(14), dp(10));

        // 頂部標題列
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(0, 0, 0, dp(8));

        TextView title = new TextView(this);
        title.setText("雙地電子紙天氣看板設定");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(Color.BLACK);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        topBar.addView(title, titleLp);

        Button btnCancel = makeBtn("取消返回", false);
        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setResult(RESULT_CANCELED);
                finish();
            }
        });
        topBar.addView(btnCancel);

        View spacer = new View(this);
        topBar.addView(spacer, new LinearLayout.LayoutParams(dp(10), 1));

        Button btnSave = makeBtn("儲存並套用", true);
        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveAndFinish();
            }
        });
        topBar.addView(btnSave);
        root.addView(topBar);

        View divider = new View(this);
        divider.setBackgroundColor(Color.BLACK);
        root.addView(divider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(2)));

        // 中央橫式雙欄滾動區
        LinearLayout columns = new LinearLayout(this);
        columns.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams colsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        colsLp.topMargin = dp(10);

        ScrollView leftScroll = new ScrollView(this);
        leftScroll.setFillViewport(true);
        leftScroll.addView(buildLeftLocationsPane());
        LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        leftLp.rightMargin = dp(8);
        columns.addView(leftScroll, leftLp);

        ScrollView rightScroll = new ScrollView(this);
        rightScroll.setFillViewport(true);
        rightScroll.addView(buildRightScheduleAndPowerPane());
        LinearLayout.LayoutParams rightLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        rightLp.leftMargin = dp(8);
        columns.addView(rightScroll, rightLp);

        root.addView(columns, colsLp);
        setContentView(root);
    }

    private LinearLayout buildLeftLocationsPane() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        box.addView(makeSectionHeader("1. 顯示地區設定（左右兩地皆可更換）"));

        // 地點一卡片
        LinearLayout card1 = createLocationCard("左欄地點（地點一）", true);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.topMargin = dp(10);
        box.addView(card1, cardLp);

        // 地點二卡片
        LinearLayout card2 = createLocationCard("右欄地點（地點二）", false);
        box.addView(card2, cardLp);

        // 互換按鈕
        Button btnSwap = makeBtn("⇄ 左右互換兩地位置", false);
        btnSwap.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                LocationConfig tmp = draftCityOne;
                draftCityOne = draftCityTwo;
                draftCityTwo = tmp;
                refreshCitySummaries();
            }
        });
        LinearLayout.LayoutParams swapLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        swapLp.topMargin = dp(10);
        box.addView(btnSwap, swapLp);

        return box;
    }

    private LinearLayout createLocationCard(String label, final boolean isCityOne) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(cardBg(Color.WHITE, Color.BLACK, 1, 8));
        card.setPadding(dp(12), dp(10), dp(12), dp(10));

        TextView head = new TextView(this);
        head.setText(label);
        head.setTextColor(Color.DKGRAY);
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        head.setTypeface(null, Typeface.BOLD);
        card.addView(head);

        TextView summary = new TextView(this);
        summary.setTextColor(Color.BLACK);
        summary.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        summary.setPadding(0, dp(4), 0, dp(8));
        card.addView(summary);
        if (isCityOne) {
            cityOneSummary = summary;
        } else {
            cityTwoSummary = summary;
        }

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        Button btnCatalog = makeBtn("台灣清單挑選", false);
        btnCatalog.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showTaiwanCatalogDialog(isCityOne);
            }
        });

        Button btnOnline = makeBtn("線上搜尋地名", true);
        btnOnline.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showOnlineSearchDialog(isCityOne);
            }
        });

        Button btnManual = makeBtn("手動微調", false);
        btnManual.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showManualLocationDialog(isCityOne);
            }
        });

        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        bLp.rightMargin = dp(6);
        btnRow.addView(btnCatalog, bLp);
        btnRow.addView(btnOnline, bLp);
        LinearLayout.LayoutParams bLpLast = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.85f);
        btnRow.addView(btnManual, bLpLast);

        card.addView(btnRow);
        return card;
    }

    private LinearLayout buildRightScheduleAndPowerPane() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        box.addView(makeSectionHeader("2. 每日固定更新時段（可編輯多組）"));

        LinearLayout schedCard = new LinearLayout(this);
        schedCard.setOrientation(LinearLayout.VERTICAL);
        schedCard.setBackground(cardBg(Color.WHITE, Color.BLACK, 1, 8));
        schedCard.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.topMargin = dp(10);

        slotsContainer = new LinearLayout(this);
        slotsContainer.setOrientation(LinearLayout.VERTICAL);
        schedCard.addView(slotsContainer);

        // 新增按鈕
        Button btnAddSlot = makeBtn("＋ 新增一組每日更新時段", true);
        btnAddSlot.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openTimePicker(null);
            }
        });
        LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        addLp.topMargin = dp(8);
        schedCard.addView(btnAddSlot, addLp);

        // 快速範本列
        TextView presetTitle = new TextView(this);
        presetTitle.setText("一鍵套用常用排程範本：");
        presetTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        presetTitle.setTextColor(Color.DKGRAY);
        presetTitle.setPadding(0, dp(10), 0, dp(4));
        schedCard.addView(presetTitle);

        LinearLayout presetRow = new LinearLayout(this);
        presetRow.setOrientation(LinearLayout.HORIZONTAL);
        addPresetButton(presetRow, "2次 (06:30/18:30)", "06:30,18:30");
        addPresetButton(presetRow, "3次 (早/午/晚)", "06:30,12:30,18:30");
        addPresetButton(presetRow, "4次 (每6小時)", "06:30,12:30,18:30,22:30");
        schedCard.addView(presetRow);

        box.addView(schedCard, cardLp);

        // 電源與顯示區塊
        TextView powerHead = makeSectionHeader("3. 省電、Wi-Fi 與螢幕顯示選項");
        LinearLayout.LayoutParams headLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headLp.topMargin = dp(12);
        box.addView(powerHead, headLp);

        LinearLayout powerCard = new LinearLayout(this);
        powerCard.setOrientation(LinearLayout.VERTICAL);
        powerCard.setBackground(cardBg(Color.WHITE, Color.BLACK, 1, 8));
        powerCard.setPadding(dp(12), dp(8), dp(12), dp(10));

        cbAutoWifi = makeCheck("更新完自動關閉 Wi-Fi（平時斷網極致省電・推薦）", prefs.isAutoToggleWifi());
        cbKeepScreenOn = makeCheck("前景常駐定時模式（防進入文石休眠，配合 0% 背光・BOOX 必開）", prefs.isKeepScreenOn());
        cbReverseLandscape = makeCheck("橫向畫面旋轉 180°（依 USB 充電線方向調整）", prefs.isReverseLandscape());
        cbExportScreensaver = makeCheck("同步匯出滿版待機圖至 /Pictures/BooxWeather/screensaver.png", prefs.isExportScreensaverPng());

        powerCard.addView(cbAutoWifi);
        powerCard.addView(cbKeepScreenOn);
        powerCard.addView(cbReverseLandscape);
        powerCard.addView(cbExportScreensaver);

        btnScreensaverRotation = makeBtn("待機圖方向：" + ScreensaverRotation.labelForMode(draftScreensaverRotationMode), false);
        btnScreensaverRotation.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showScreensaverRotationDialog();
            }
        });
        LinearLayout.LayoutParams rotLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rotLp.topMargin = dp(6);
        powerCard.addView(btnScreensaverRotation, rotLp);

        Button btnSyncDeskClock = makeBtn("將目前時段同步至 BOOX 系統無聲鬧鐘（拔線純電池喚醒必備）", false);
        btnSyncDeskClock.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                List<ScheduleCalculator.TimeSlot> slots = new ArrayList<>(draftSlots);
                prefs.setScheduleSlots(slots);
                Toast.makeText(
                        SettingsActivity.this,
                        "正在逐筆寫入 " + slots.size() + " 組無聲鬧鐘，請稍候約 " + slots.size() + " 秒…",
                        Toast.LENGTH_SHORT
                ).show();
                OnyxDeskClockBridge.syncAllDailyAlarmsSequential(SettingsActivity.this, slots);
            }
        });
        LinearLayout.LayoutParams batLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        batLp.topMargin = dp(8);
        powerCard.addView(btnSyncDeskClock, batLp);

        Button btnOpenClock = makeBtn("開啟 BOOX 系統時鐘（檢查或刪除舊鬧鐘）", false);
        btnOpenClock.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                OnyxDeskClockBridge.openSystemDeskClock(SettingsActivity.this);
            }
        });
        powerCard.addView(btnOpenClock, batLp);

        Button btnTestWake = makeBtn("實測：2 分鐘後純電池硬體喚醒（自動設無聲鬧鐘並關 Wi-Fi）", true);
        btnTestWake.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // 設定 2 分鐘後的整點分鐘為純電池 [standby] 硬體喚醒實測目標
                long targetMs = System.currentTimeMillis() + 120_000L;
                java.util.TimeZone tz = java.util.TimeZone.getDefault();
                java.util.Calendar cal = java.util.Calendar.getInstance(tz);
                cal.setTimeInMillis(targetMs);
                int h = cal.get(java.util.Calendar.HOUR_OF_DAY);
                int m = cal.get(java.util.Calendar.MINUTE);

                String targetKey = ScheduleCalculator.minuteKey(targetMs, tz);
                prefs.setTestTargetMinuteKey(targetKey);
                prefs.setLastTriggeredMinuteKey("");
                prefs.setAutoToggleWifi(true);

                boolean ok = OnyxDeskClockBridge.registerOneShotSilentTestAlarm(SettingsActivity.this, h, m);
                // 先主動關閉 Wi-Fi，讓使用者拔掉 USB 靜候 2 分鐘驗證純電池喚醒
                new WifiController(SettingsActivity.this).releaseAndMaybeTurnOff(true);

                Toast.makeText(
                        SettingsActivity.this,
                        ok
                                ? String.format(Locale.US, "已寫入 %02d:%02d 無聲系統鬧鐘並關閉 Wi-Fi！請拔掉 USB 線放著等 2 分鐘觀察自動喚醒", h, m)
                                : "寫入系統鬧鐘失敗，請確認 BOOX 內建時鐘已啟用",
                        Toast.LENGTH_LONG
                ).show();
                setResult(RESULT_CANCELED);
                finish();
            }
        });
        powerCard.addView(btnTestWake, batLp);

        TextView logTitle = new TextView(this);
        logTitle.setText("最近定時喚醒紀錄：");
        logTitle.setTextColor(Color.DKGRAY);
        logTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        logTitle.setTypeface(null, Typeface.BOLD);
        logTitle.setPadding(0, dp(8), 0, dp(2));
        powerCard.addView(logTitle);

        TextView logBody = new TextView(this);
        logBody.setText(prefs.getWakeEventLog());
        logBody.setTextColor(Color.BLACK);
        logBody.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        logBody.setBackground(cardBg(0xFFF2F2F2, Color.LTGRAY, 1, 6));
        logBody.setPadding(dp(8), dp(6), dp(8), dp(6));
        powerCard.addView(logBody);

        box.addView(powerCard, cardLp);
        return box;
    }

    private void addPresetButton(LinearLayout row, String label, final String csv) {
        Button b = makeBtn(label, false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                draftSlots.clear();
                draftSlots.addAll(ScheduleCalculator.parseSlots(csv));
                rebuildSlotsList();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = dp(4);
        row.addView(b, lp);
    }

    private CheckBox makeCheck(String text, boolean checked) {
        CheckBox cb = new CheckBox(this);
        cb.setText(text);
        cb.setChecked(checked);
        cb.setTextColor(Color.BLACK);
        cb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        cb.setPadding(dp(4), dp(6), dp(4), dp(6));
        return cb;
    }

    private void refreshCitySummaries() {
        cityOneSummary.setText(formatCitySummary(draftCityOne));
        cityTwoSummary.setText(formatCitySummary(draftCityTwo));
    }

    private String formatCitySummary(LocationConfig c) {
        return String.format(
                Locale.US,
                "%s\n座標：%.4f, %.4f ｜ 時區：%s\n警特報關鍵字：%s",
                c.name,
                c.latitude,
                c.longitude,
                c.timezone,
                c.alertKeywords.isEmpty() ? "（無／非台灣地區）" : c.alertKeywordsCsv()
        );
    }

    private void rebuildSlotsList() {
        slotsContainer.removeAllViews();
        int idx = 1;
        for (final ScheduleCalculator.TimeSlot slot : draftSlots) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(8), dp(5), dp(8), dp(5));
            row.setBackground(cardBg(0xFFF2F2F2, Color.LTGRAY, 1, 6));

            TextView tv = new TextView(this);
            tv.setText("時段 " + (idx++) + "：  " + slot.format());
            tv.setTextColor(Color.BLACK);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            tv.setTypeface(null, Typeface.BOLD);
            row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            Button btnEdit = makeBtn("修改", false);
            btnEdit.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openTimePicker(slot);
                }
            });
            row.addView(btnEdit);

            View gap = new View(this);
            row.addView(gap, new LinearLayout.LayoutParams(dp(6), 1));

            Button btnDel = makeBtn("刪除", false);
            btnDel.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (draftSlots.size() <= 1) {
                        Toast.makeText(SettingsActivity.this, "至少需保留 1 組更新時段", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    draftSlots.remove(slot);
                    rebuildSlotsList();
                }
            });
            row.addView(btnDel);

            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowLp.bottomMargin = dp(6);
            slotsContainer.addView(row, rowLp);
        }
    }

    private void openTimePicker(final ScheduleCalculator.TimeSlot editing) {
        int initH = editing != null ? editing.hour : 12;
        int initM = editing != null ? editing.minute : 30;
        TimePickerDialog dialog = new TimePickerDialog(
                this,
                new TimePickerDialog.OnTimeSetListener() {
                    @Override
                    public void onTimeSet(TimePicker view, int hourOfDay, int minute) {
                        if (editing != null) {
                            draftSlots.remove(editing);
                        }
                        draftSlots.add(new ScheduleCalculator.TimeSlot(hourOfDay, minute));
                        rebuildSlotsList();
                    }
                },
                initH,
                initM,
                true
        );
        dialog.setTitle(editing == null ? "新增每日更新時刻（24小時制）" : "修改更新時刻（24小時制）");
        dialog.show();
    }

    private void showTaiwanCatalogDialog(final boolean isCityOne) {
        final List<LocationConfig> all = TaiwanLocationsCatalog.getAll();
        String[] labels = new String[all.size()];
        for (int i = 0; i < all.size(); i++) {
            LocationConfig c = all.get(i);
            labels[i] = String.format(Locale.US, "%s  (%.3f, %.3f)", c.name, c.latitude, c.longitude);
        }
        new AlertDialog.Builder(this)
                .setTitle(isCityOne ? "選擇左欄地區（台灣常用清單）" : "選擇右欄地區（台灣常用清單）")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        applyDraftLocation(isCityOne, all.get(which));
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void showOnlineSearchDialog(final boolean isCityOne) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(12), dp(18), dp(8));

        TextView hint = new TextView(this);
        hint.setText("輸入台灣鄉鎮市區或國外城市名稱（例如：三義、竹北、大安、東京、Osaka），將透過 Open-Meteo 免費查詢精準座標與時區：");
        hint.setTextColor(Color.BLACK);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        box.addView(hint);

        final EditText input = new EditText(this);
        input.setHint("請輸入地名…");
        input.setSingleLine(true);
        box.addView(input);

        new AlertDialog.Builder(this)
                .setTitle(isCityOne ? "線上搜尋左欄地點" : "線上搜尋右欄地點")
                .setView(box)
                .setPositiveButton("開始搜尋", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String q = input.getText().toString().trim();
                        if (q.isEmpty()) {
                            Toast.makeText(SettingsActivity.this, "請輸入地名", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        runOnlineLocationSearch(q, isCityOne);
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void runOnlineLocationSearch(final String query, final boolean isCityOne) {
        Toast.makeText(this, "正在連線搜尋「" + query + "」…", Toast.LENGTH_SHORT).show();
        bgExecutor.execute(new Runnable() {
            @Override
            public void run() {
                WifiController wifi = new WifiController(SettingsActivity.this);
                try {
                    if (!wifi.isNetworkConnected()) {
                        wifi.ensureWifiConnected();
                    }
                    Tls12HttpClient http = new Tls12HttpClient(SettingsActivity.this);
                    final List<GeocodingParser.Candidate> results = http.searchLocations(query);
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (isFinishing()) return;
                            if (results.isEmpty()) {
                                Toast.makeText(SettingsActivity.this, "查無相符地點，建議改用縣市名稱或手動輸入座標", Toast.LENGTH_LONG).show();
                                return;
                            }
                            showGeocodingCandidates(results, isCityOne);
                        }
                    });
                } catch (final Exception e) {
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (isFinishing()) return;
                            Toast.makeText(SettingsActivity.this, "線上搜尋失敗，請確認 Wi-Fi 已連線", Toast.LENGTH_LONG).show();
                        }
                    });
                } finally {
                    wifi.releaseAndMaybeTurnOff(false);
                }
            }
        });
    }

    private void showGeocodingCandidates(final List<GeocodingParser.Candidate> candidates, final boolean isCityOne) {
        String[] labels = new String[candidates.size()];
        for (int i = 0; i < candidates.size(); i++) {
            GeocodingParser.Candidate c = candidates.get(i);
            labels[i] = c.displayName + "\n" + c.detailLabel;
        }
        new AlertDialog.Builder(this)
                .setTitle("選擇搜尋結果")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        applyDraftLocation(isCityOne, candidates.get(which).locationConfig);
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void showManualLocationDialog(final boolean isCityOne) {
        final LocationConfig cur = isCityOne ? draftCityOne : draftCityTwo;
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(18), dp(10), dp(18), dp(8));

        final EditText etName = addLabeledField(form, "顯示名稱（例：台中市南屯區）", cur.name, InputType.TYPE_CLASS_TEXT);
        final EditText etLat = addLabeledField(form, "緯度 Latitude（例：24.1381）", String.format(Locale.US, "%.4f", cur.latitude), InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        final EditText etLon = addLabeledField(form, "經度 Longitude（例：120.6423）", String.format(Locale.US, "%.4f", cur.longitude), InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        final EditText etTz = addLabeledField(form, "時區（台灣填 Asia/Taipei）", cur.timezone, InputType.TYPE_CLASS_TEXT);
        final EditText etKws = addLabeledField(form, "NCDR 警特報關鍵字（逗號分隔，海外可留空）", cur.alertKeywordsCsv(), InputType.TYPE_CLASS_TEXT);

        ScrollView sv = new ScrollView(this);
        sv.addView(form);

        new AlertDialog.Builder(this)
                .setTitle(isCityOne ? "手動編輯左欄地點" : "手動編輯右欄地點")
                .setView(sv)
                .setPositiveButton("確定", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        try {
                            String name = etName.getText().toString().trim();
                            double lat = Double.parseDouble(etLat.getText().toString().trim());
                            double lon = Double.parseDouble(etLon.getText().toString().trim());
                            if (lat < -90 || lat > 90 || lon < -180 || lon > 180) {
                                Toast.makeText(SettingsActivity.this, "經緯度數值超出合法範圍", Toast.LENGTH_SHORT).show();
                                return;
                            }
                            String tz = etTz.getText().toString().trim();
                            List<String> kws = LocationConfig.parseKeywordsCsv(etKws.getText().toString());
                            applyDraftLocation(isCityOne, new LocationConfig(name, lat, lon, tz, kws));
                        } catch (NumberFormatException e) {
                            Toast.makeText(SettingsActivity.this, "經緯度格式錯誤，請輸入數字", Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private EditText addLabeledField(LinearLayout parent, String label, String value, int inputType) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(Color.BLACK);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tv.setTypeface(null, Typeface.BOLD);
        parent.addView(tv);

        EditText et = new EditText(this);
        et.setText(value);
        et.setInputType(inputType);
        et.setSingleLine(true);
        parent.addView(et);
        return et;
    }

    private void applyDraftLocation(boolean isCityOne, LocationConfig loc) {
        if (isCityOne) {
            draftCityOne = loc;
        } else {
            draftCityTwo = loc;
        }
        refreshCitySummaries();
    }

    private void showScreensaverRotationDialog() {
        new AlertDialog.Builder(this)
                .setTitle("選擇待機圖匯出旋轉方向（BOOX 滿版 1072×1448）")
                .setSingleChoiceItems(ScreensaverRotation.allLabels(), draftScreensaverRotationMode, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        draftScreensaverRotationMode = which;
                        btnScreensaverRotation.setText("待機圖方向：" + ScreensaverRotation.labelForMode(draftScreensaverRotationMode));
                        dialog.dismiss();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void openBatteryOptimizationSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                if (pm != null && pm.isIgnoringBatteryOptimizations(getPackageName())) {
                    Toast.makeText(this, "已允許略過系統電池最佳化！", Toast.LENGTH_SHORT).show();
                    return;
                }
                Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                intent.setData(Uri.parse("package:" + getPackageName()));
                startActivity(intent);
            } catch (Exception e) {
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            }
        }
    }

    private void saveAndFinish() {
        boolean locationChanged = !draftCityOne.equals(prefs.getCityOne())
                || !draftCityTwo.equals(prefs.getCityTwo());

        List<ScheduleCalculator.TimeSlot> newSlots = new ArrayList<>(draftSlots);
        boolean slotsChanged = !ScheduleCalculator.serializeSlots(newSlots)
                .equals(ScheduleCalculator.serializeSlots(prefs.getScheduleSlots()));

        prefs.setCityOne(draftCityOne);
        prefs.setCityTwo(draftCityTwo);
        prefs.setScheduleSlots(newSlots);
        prefs.setAutoToggleWifi(cbAutoWifi.isChecked());
        prefs.setKeepScreenOn(cbKeepScreenOn.isChecked());
        prefs.setReverseLandscape(cbReverseLandscape.isChecked());
        prefs.setExportScreensaverPng(cbExportScreensaver.isChecked());
        prefs.setScreensaverRotationMode(draftScreensaverRotationMode);

        // 若更新時段有異動，自動逐筆將所有新時段寫入 BOOX 內建時鐘的無聲硬體喚醒鬧鐘
        if (slotsChanged) {
            OnyxDeskClockBridge.syncAllDailyAlarmsSequential(this, newSlots);
        }

        Intent result = new Intent();
        result.putExtra(EXTRA_NEED_SYNC, locationChanged || prefs.getLastSyncMillis() == 0L);
        setResult(RESULT_OK, result);
        finish();
    }
}
