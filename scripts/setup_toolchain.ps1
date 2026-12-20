<#
.SYNOPSIS
    於專案內的 .toolchain 目錄建置可攜式 Android 本機編譯工具鏈（免安裝 Android Studio）。
    包含：Portable OpenJDK 17、Gradle 8.7、Android SDK Command-Line Tools（API 34 + build-tools 34.0.0 + platform-tools）與 Release 簽名金鑰。
#>
param(
    [switch]$Force
)

$ErrorActionPreference = "Stop"
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

$ProjectRoot = Split-Path -Parent $PSScriptRoot
$ToolchainDir = Join-Path $ProjectRoot ".toolchain"
$DownloadsDir = Join-Path $ToolchainDir "downloads"
$JdkDir = Join-Path $ToolchainDir "jdk-17"
$GradleDir = Join-Path $ToolchainDir "gradle-8.7"
$AndroidSdkDir = Join-Path $ToolchainDir "android-sdk"
$CmdlineToolsLatest = Join-Path $AndroidSdkDir "cmdline-tools\latest"
$KeystoreDir = Join-Path $ToolchainDir "keystore"
$KeystoreFile = Join-Path $KeystoreDir "boox-weather.jks"

New-Item -ItemType Directory -Force -Path $ToolchainDir, $DownloadsDir, $AndroidSdkDir, $KeystoreDir | Out-Null

function Download-File {
    param(
        [string]$Url,
        [string]$OutFile
    )
    Write-Host "下載中: $Url" -ForegroundColor Cyan
    & curl.exe -fL --retry 3 --retry-delay 2 -o $OutFile $Url
    if ($LASTEXITCODE -ne 0 -or !(Test-Path $OutFile)) {
        throw "下載失敗: $Url"
    }
}

# 1. Portable OpenJDK 17 (Eclipse Temurin)
$JavaExe = Join-Path $JdkDir "bin\java.exe"
if ($Force -or !(Test-Path $JavaExe)) {
    Write-Host "=== [1/4] 安裝可攜式 OpenJDK 17 ===" -ForegroundColor Green
    $JdkZip = Join-Path $DownloadsDir "temurin-jdk17.zip"
    if ($Force -or !(Test-Path $JdkZip)) {
        Download-File -Url "https://api.adoptium.net/v3/binary/latest/17/ga/windows/x64/jdk/hotspot/normal/eclipse?project=jdk" -OutFile $JdkZip
    }
    $JdkExtractTmp = Join-Path $ToolchainDir "jdk-tmp"
    if (Test-Path $JdkExtractTmp) { Remove-Item -Recurse -Force $JdkExtractTmp }
    if (Test-Path $JdkDir) { Remove-Item -Recurse -Force $JdkDir }
    Expand-Archive -Path $JdkZip -DestinationPath $JdkExtractTmp -Force
    $InnerJdk = Get-ChildItem -Directory $JdkExtractTmp | Select-Object -First 1
    Move-Item -Path $InnerJdk.FullName -Destination $JdkDir
    Remove-Item -Recurse -Force $JdkExtractTmp
} else {
    Write-Host "[1/4] OpenJDK 17 已就緒: $JdkDir" -ForegroundColor DarkGray
}

# 2. Portable Gradle 8.7
$GradleBat = Join-Path $GradleDir "bin\gradle.bat"
if ($Force -or !(Test-Path $GradleBat)) {
    Write-Host "=== [2/4] 安裝可攜式 Gradle 8.7 ===" -ForegroundColor Green
    $GradleZip = Join-Path $DownloadsDir "gradle-8.7-bin.zip"
    if ($Force -or !(Test-Path $GradleZip)) {
        Download-File -Url "https://services.gradle.org/distributions/gradle-8.7-bin.zip" -OutFile $GradleZip
    }
    $GradleExtractTmp = Join-Path $ToolchainDir "gradle-tmp"
    if (Test-Path $GradleExtractTmp) { Remove-Item -Recurse -Force $GradleExtractTmp }
    if (Test-Path $GradleDir) { Remove-Item -Recurse -Force $GradleDir }
    Expand-Archive -Path $GradleZip -DestinationPath $GradleExtractTmp -Force
    $InnerGradle = Get-ChildItem -Directory $GradleExtractTmp | Select-Object -First 1
    Move-Item -Path $InnerGradle.FullName -Destination $GradleDir
    Remove-Item -Recurse -Force $GradleExtractTmp
} else {
    Write-Host "[2/4] Gradle 8.7 已就緒: $GradleDir" -ForegroundColor DarkGray
}

# 3. Android SDK Command-Line Tools + API 34 + Build-Tools 34.0.0 + Platform-Tools
$SdkManagerBat = Join-Path $CmdlineToolsLatest "bin\sdkmanager.bat"
if ($Force -or !(Test-Path $SdkManagerBat)) {
    Write-Host "=== [3/4] 安裝 Android Command-Line Tools ===" -ForegroundColor Green
    $CmdZip = Join-Path $DownloadsDir "commandlinetools-win.zip"
    if ($Force -or !(Test-Path $CmdZip)) {
        $Urls = @(
            "https://dl.google.com/android/repository/commandlinetools-win-13114758_latest.zip",
            "https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip"
        )
        $Downloaded = $false
        foreach ($u in $Urls) {
            try {
                Download-File -Url $u -OutFile $CmdZip
                $Downloaded = $true
                break
            } catch {
                Write-Host "嘗試下一個下載來源..." -ForegroundColor Yellow
            }
        }
        if (-not $Downloaded) { throw "無法下載 Android Command-Line Tools" }
    }
    $CmdExtractTmp = Join-Path $ToolchainDir "cmdline-tmp"
    if (Test-Path $CmdExtractTmp) { Remove-Item -Recurse -Force $CmdExtractTmp }
    if (Test-Path $CmdlineToolsLatest) { Remove-Item -Recurse -Force $CmdlineToolsLatest }
    New-Item -ItemType Directory -Force -Path (Split-Path -Parent $CmdlineToolsLatest) | Out-Null
    Expand-Archive -Path $CmdZip -DestinationPath $CmdExtractTmp -Force
    $InnerCmd = Join-Path $CmdExtractTmp "cmdline-tools"
    Move-Item -Path $InnerCmd -Destination $CmdlineToolsLatest
    Remove-Item -Recurse -Force $CmdExtractTmp
} else {
    Write-Host "[3/4] Android Command-Line Tools 已就緒" -ForegroundColor DarkGray
}

$env:JAVA_HOME = $JdkDir
$env:ANDROID_HOME = $AndroidSdkDir
$env:ANDROID_SDK_ROOT = $AndroidSdkDir
$env:PATH = "$JdkDir\bin;$GradleDir\bin;$CmdlineToolsLatest\bin;$AndroidSdkDir\platform-tools;$env:PATH"

$PlatformJar = Join-Path $AndroidSdkDir "platforms\android-34\android.jar"
$BuildToolsDir = Join-Path $AndroidSdkDir "build-tools\34.0.0"
$AdbExe = Join-Path $AndroidSdkDir "platform-tools\adb.exe"

if ($Force -or !(Test-Path $PlatformJar) -or !(Test-Path $BuildToolsDir) -or !(Test-Path $AdbExe)) {
    Write-Host "=== [3b/4] 透過 sdkmanager 安裝 Android 34 SDK、Build-Tools 34.0.0 與 ADB ===" -ForegroundColor Green
    $YesLines = (1..30 | ForEach-Object { "y" }) -join "`r`n"
    $YesLines | & $SdkManagerBat --sdk_root="$AndroidSdkDir" --licenses | Out-Null
    $YesLines | & $SdkManagerBat --sdk_root="$AndroidSdkDir" "platforms;android-34" "build-tools;34.0.0" "platform-tools"
    if ($LASTEXITCODE -ne 0) {
        throw "sdkmanager 安裝套件失敗（代碼 $LASTEXITCODE）"
    }
}

# Write local.properties
$EscapedSdk = $AndroidSdkDir.Replace("\", "\\")
Set-Content -Path (Join-Path $ProjectRoot "local.properties") -Value "sdk.dir=$EscapedSdk" -Encoding ASCII

# 4. Generate local Release Keystore
if (!(Test-Path $KeystoreFile)) {
    Write-Host "=== [4/4] 產生本機 APK Release 簽名金鑰 ===" -ForegroundColor Green
    $KeytoolExe = Join-Path $JdkDir "bin\keytool.exe"
    & $KeytoolExe -genkeypair -v `
        -keystore $KeystoreFile `
        -storetype PKCS12 `
        -storepass "booxweather" `
        -keypass "booxweather" `
        -alias "booxweather" `
        -keyalg RSA `
        -keysize 2048 `
        -validity 10000 `
        -dname "CN=BooxWeather, OU=Personal, O=BooxWeather, L=Taichung, S=Taiwan, C=TW"
    if ($LASTEXITCODE -ne 0) {
        throw "keytool 產生簽名金鑰失敗"
    }
} else {
    Write-Host "[4/4] 簽名金鑰已存在: $KeystoreFile" -ForegroundColor DarkGray
}

Write-Host ""
Write-Host "工具鏈安裝完成！接下來可執行 .\scripts\build_apk.ps1 編譯 APK。" -ForegroundColor Green
