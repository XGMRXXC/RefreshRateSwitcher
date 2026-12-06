# 一键构建 MIUIX Compose 版 APK（Gradle 9.3.1 + Kotlin 2.5.0 + AndroidX Compose 1.13.0 + MIUIX 0.9.5-rc04）
$ErrorActionPreference = 'Stop'
$env:JAVA_HOME = "D:\android-build\jdk\jdk-21.0.12.1+1"
$gradle = "D:\android-build\gradle\gradle-9.3.1\bin\gradle.bat"
$proj   = "D:\android-build\capp"

if (-not (Test-Path $gradle)) { throw "未找到 Gradle: $gradle" }
if (-not (Test-Path "$proj\settings.gradle.kts")) { throw "未找到工程: $proj" }

Set-Location $proj
& $gradle :app:assembleRelease --console=plain

$apk = "$proj\app\build\outputs\apk\release\app-release.apk"
if (-not (Test-Path $apk)) { throw "构建失败：未生成 APK" }
Get-Item $apk | ForEach-Object { "APK: {0}  {1:N2} MB" -f $_.FullName, ($_.Length/1MB) }
