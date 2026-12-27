# BOOX Poke Pro 雙城市橫式電子紙天氣看板（獨立 APK）

將 **Onyx BOOX Poke Pro（Android 6.0.1 / API 23、6 吋 300 PPI E-Ink Carta HD、橫式 1448×1072）** 改造成一台**完全獨立運作、免自備主機、免越獄／免 Root、可直接在 App 內自由更換兩地與多組每日更新時刻**的高對比電子紙天氣看板。

## 看板實際渲染預覽（1448 × 1072 橫式 300 PPI）

| 常態版（雙城市即時氣象＋24 小時曲線＋4 日預報） | 含 NCDR 台灣氣象警特報橫幅與低電量反白警示 |
| :---: | :---: |
| ![常態雙地電子紙看板](docs/images/preview_boox_landscape.png) | ![含警特報與低電量警示版](docs/images/preview_boox_alerts.png) |

## 核心特色

- **高對比大字電子紙排版、體感溫度雙曲線與 3 階灰階降雨視覺化（v1.0.9）**：全版字體針對 6 吋遠距閱讀放大；24 小時趨勢同時繪製粗黑實線（氣溫）與淺灰虛線（體感，附交叉防重疊），並將 3 小時累計雨量、未來 4 日雨量與今日降雨膠囊全面改為去重複單位的簡潔純數字呈現，上下共用同一套 3 階灰階（`10–24%` 淺灰、`25–49%` 中灰、`≥ 50%` 純黑；`< 10%` 與 `< 0.5mm` 留白不干擾）。
- **完全單機獨立 APK（僅 ~180 KB）**：零雲端伺服器依賴、免 API Key；APK 直接透過 Wi-Fi 抓取 Open-Meteo 免費氣象與空氣品質 API、Open-Meteo 地名搜尋 API，以及 NCDR 台灣民生示警公開資料。
- **App 內隨時調整兩個地區**：
  - 預設左欄 **台中市南屯區**（`24.1381, 120.6423`）、右欄 **苗栗縣三義鄉**（`24.4131, 120.7704`）。
  - 支援 **離線台灣 22 縣市熱門行政區快速挑選**、**Open-Meteo 線上搜尋國內外任意鄉鎮城市**、**手動微調名稱／經緯度／警特報關鍵字** 與 **左右互換兩地**。
- **App 內編輯任意多組每日更新時刻**：
  - 預設 `06:30`、`18:30`，可透過 24 小時 `TimePicker` 任意新增、修改、刪除多組時段，並提供 2／3／4 次常用範本。
- **免 Root 突破 BOOX 3.3.2 休眠鬧鐘封鎖（純電池超長續航）**：
  - 針對文石 BOOX 3.3.2 系統封鎖第三方 `AlarmManager` 與 `WakeLock` 的限制，透過標準 `com.android.alarm.permission.SET_ALARM` 權限**佇列逐筆橋接 BOOX 系統白名單時鐘（`com.onyx.deskclock`）建立無聲每日喚醒鬧鐘**。
  - 拔掉 USB 線後，BOOX 在 5 秒無觸控即自動進入硬體 `[standby]` 深度省電；到點瞬間由系統無聲鬧鐘硬體喚醒 → 自動開啟 Wi-Fi 抓兩地天氣與警特報 → 自動關閉無聲鬧鐘並跳回全螢幕看板黑白全刷去殘影 → 自動關閉 Wi-Fi → 5 秒後回到 `[standby]`。
  - 亦同時支援前景 `ACTION_TIME_TICK` 逾期補觸發與插電常駐模式。
- **Android 6.0 現代 HTTPS 修補**：內建最新 Mozilla `cacert.pem` 憑證束，採逐張抽取 `BEGIN/END CERTIFICATE` 解析（`PemCertLoader`）並強制 TLS 1.2，解決 Android 6.0 舊系統缺少 Let's Encrypt `ISRG Root X1` 與無法解析新版 Ed25519 憑證的問題。
- **免 Root 自動同步 BOOX 系統待機圖（屏保 1–3）＋真正深度休眠（v1.0.11）**：每次更新完天氣除匯出 `/Pictures/BooxWeather/screensaver.png` 外，亦自動偵測並原地覆寫 BOOX 系統底層 `/data/local/assets/images/standby-1..3.png`（精準對應實體 1448×1072 方向），**即使韌體無透明屏保，進入真正深度休眠時也能永遠顯示最新天氣看板**，大幅拉長純電池續航。
- **本機輕量編譯（免裝 Android Studio）**：內附全自動 PowerShell 腳本，於專案內建置可攜式 JDK 17 + Gradle 8.7 + Android SDK 一鍵測試與產出簽名 APK。

## 專案目錄結構

```text
boox_weather/
├── app/src/main/
│   ├── AndroidManifest.xml
│   ├── res/raw/cacert.pem                    # 內建 Mozilla CA 憑證（修補 Android 6.0 HTTPS）
│   └── java/com/booxweather/
│       ├── core/                             # 跨平台核心（氣象/空品/警特報/農曆/排程/繪圖引擎/PEM載入器）
│       ├── data/                             # AppPreferences 與 LocalCacheStore 離線快取
│       ├── net/                              # Tls12HttpClient（TLS 1.2 + 合併憑證信任鏈）
│       ├── power/                            # WifiController、OnyxDeskClockBridge、DeskClockWakeReceiver
│       ├── service/                          # WeatherSyncService 背景同步與待機圖匯出
│       └── ui/                               # MainActivity、SettingsActivity 與 ScreensaverExporter
├── app/src/test/                             # JUnit 單元測試（排程、氣象、警特報、農曆、憑證與幾何邊界）
├── preview/                                  # 桌面 JVM 預覽圖產生器（與 APK 共用同一套繪圖引擎）
├── scripts/
│   ├── setup_toolchain.ps1                   # Windows 一鍵建置可攜式 JDK 17 + Gradle 8.7 + Android SDK
│   └── build_apk.ps1                         # 一鍵執行測試、產出預覽圖、編譯簽名 APK（支援 -Install）
└── docs/
    ├── BOOX_SETUP.md                         # BOOX Poke Pro 安裝、無聲鬧鐘設定與省電完整手冊
    └── images/                               # 1448×1072 看板預覽圖
```

## 本機編譯與安裝（Windows PowerShell）

```powershell
# 1. 首次使用：初始化可攜式本機工具鏈（JDK 17 + Gradle 8.7 + Android SDK，免 Android Studio）
.\scripts\setup_toolchain.ps1

# 2. 執行單元測試、產出預覽圖並編譯簽名 APK（輸出於 dist\BooxWeather-release.apk）
.\scripts\build_apk.ps1

# 3. 若 BOOX Poke Pro 已接上 USB 並開啟 USB 偵錯，可直接一鍵推送安裝
.\scripts\build_apk.ps1 -Install
```

詳細的 BOOX Poke Pro 實機安裝、系統無聲鬧鐘硬體喚醒設定與排錯手冊請參閱 **[docs/BOOX_SETUP.md](docs/BOOX_SETUP.md)**。
