<#
.SYNOPSIS
    在本機執行單元測試、產生 1448x1072 電子紙預覽圖並編譯簽名版 BOOX Poke Pro APK。
.PARAMETER SkipTests
    跳過單元測試直接編譯 APK。
.PARAMETER Install
    編譯完成後若偵測到已透過 USB 連接的 BOOX 裝置，自動使用 ADB 安裝 APK。
#>
param(
    [switch]$SkipTests,
    [switch]$Install
)

$ErrorActionPreference = "Stop"

$ProjectRoot = Split-Path -Parent $PSScriptRoot
$ToolchainDir = Join-Path $ProjectRoot ".toolchain"
$JdkDir = Join-Path $ToolchainDir "jdk-17"
$GradleDir = Join-Path $ToolchainDir "gradle-8.7"
$AndroidSdkDir = Join-Path $ToolchainDir "android-sdk"
$GradleHomeDir = Join-Path $ToolchainDir "gradle-home"
$AndroidUserHomeDir = Join-Path $ToolchainDir "android-home"
$DistDir = Join-Path $ProjectRoot "dist"

$GradleBat = Join-Path $GradleDir "bin\gradle.bat"
if (!(Test-Path $GradleBat) -or !(Test-Path (Join-Path $JdkDir "bin\java.exe"))) {
    throw "尚未初始化本機編譯工具鏈，請先執行 .\scripts\setup_toolchain.ps1"
}

New-Item -ItemType Directory -Force -Path $DistDir, $GradleHomeDir, $AndroidUserHomeDir | Out-Null

$env:JAVA_HOME = $JdkDir
$env:ANDROID_HOME = $AndroidSdkDir
$env:ANDROID_SDK_ROOT = $AndroidSdkDir
$env:ANDROID_USER_HOME = $AndroidUserHomeDir
$env:GRADLE_USER_HOME = $GradleHomeDir
$env:PATH = "$JdkDir\bin;$GradleDir\bin;$AndroidSdkDir\build-tools\34.0.0;$AndroidSdkDir\platform-tools;$env:PATH"

Push-Location $ProjectRoot
try {
    $Tasks = @()
    if (-not $SkipTests) {
        $Tasks += ":app:testDebugUnitTest"
        $Tasks += ":preview:run"
    }
    $Tasks += ":app:assembleRelease"

    Write-Host "=== 執行 Gradle 建置: $($Tasks -join ' ') ===" -ForegroundColor Cyan
    & $GradleBat --no-daemon @Tasks
    if ($LASTEXITCODE -ne 0) {
        throw "Gradle 建置失敗（代碼 $LASTEXITCODE）"
    }

    $BuiltApk = Join-Path $ProjectRoot "app\build\outputs\apk\release\app-release.apk"
    if (!(Test-Path $BuiltApk)) {
        throw "找不到編譯產出檔: $BuiltApk"
    }

    $OutApk = Join-Path $DistDir "BooxWeather-release.apk"
    Copy-Item -Path $BuiltApk -Destination $OutApk -Force

    # 驗證 APK 簽章
    $ApksignerBat = Join-Path $AndroidSdkDir "build-tools\34.0.0\apksigner.bat"
    if (Test-Path $ApksignerBat) {
        Write-Host "=== 驗證 APK 簽章 ===" -ForegroundColor Cyan
        & $ApksignerBat verify --verbose $OutApk
        if ($LASTEXITCODE -ne 0) {
            throw "APK 簽章驗證失敗"
        }
    }

    $SizeKB = [math]::Round((Get-Item $OutApk).Length / 1KB, 1)
    Write-Host ""
    Write-Host "編譯成功！" -ForegroundColor Green
    Write-Host "  APK 路徑 : $OutApk ($SizeKB KB)" -ForegroundColor Green
    if (Test-Path (Join-Path $DistDir "preview_boox_landscape.png")) {
        Write-Host "  預覽圖   : $(Join-Path $DistDir 'preview_boox_landscape.png')" -ForegroundColor Green
    }

    if ($Install) {
        $AdbExe = Join-Path $AndroidSdkDir "platform-tools\adb.exe"
        Write-Host "=== 透過 ADB 安裝至已連接的 BOOX 裝置 ===" -ForegroundColor Cyan
        & $AdbExe devices
        & $AdbExe install -r $OutApk
        if ($LASTEXITCODE -ne 0) {
            throw "ADB 安裝失敗，請確認 BOOX Poke Pro 已開啟 USB 偵錯並授權此電腦。"
        }
        Write-Host "已成功安裝至 BOOX 裝置！" -ForegroundColor Green
    }
} finally {
    Pop-Location
}
