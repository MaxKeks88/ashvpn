param(
    [string]$Task = "assembleOtherDebug"
)

# Сборка LinkPath на Windows.
# Скрипт сам обходит две типичные проблемы:
#   1) AGP не принимает путь с кириллицей («Мой диск») — создаётся ASCII-джанкшен;
#   2) build-каталоги выносятся из Google Drive, чтобы не синхронизировать гигабайты.
#
# Использование:
#   powershell -ExecutionPolicy Bypass -File .\build-apk.ps1
#   powershell -ExecutionPolicy Bypass -File .\build-apk.ps1 -Task assembleOtherRelease

$ErrorActionPreference = "Stop"

$projectDir = $PSScriptRoot
if (-not (Test-Path (Join-Path $projectDir "gradlew.bat"))) {
    throw "gradlew.bat не найден рядом со скриптом: $projectDir"
}

# --- ASCII-путь для Gradle ---
function Test-NonAscii([string]$s) {
    return ($s.ToCharArray() | Where-Object { [int]$_ -gt 127 } | Select-Object -First 1) -ne $null
}

$buildDir = $projectDir
if (Test-NonAscii $projectDir) {
    $buildDir = Join-Path $env:LOCALAPPDATA "ashvpn-sfa"
    $needsLink = $true
    if (Test-Path $buildDir) {
        $target = (Get-Item $buildDir -Force).Target
        $targetPath = if ($target) { @($target)[0] } else { $null }
        $sameLink = $false
        if ($targetPath -and (Test-Path $targetPath)) {
            try {
                $sameLink = (Resolve-Path $targetPath).Path -eq (Resolve-Path $projectDir).Path
            } catch {
                $sameLink = $false
            }
        }
        if ($sameLink) {
            $needsLink = $false
        } else {
            # Старый/битый джанкшен (например, после переименования папки проекта).
            cmd /c "rmdir `"$buildDir`"" | Out-Null
        }
    }
    if ($needsLink) {
        cmd /c "mklink /J `"$buildDir`" `"$projectDir`"" | Out-Null
    }
    Write-Host "Gradle работает через джанкшен: $buildDir -> $projectDir"
}

# --- Android SDK ---
$sdk = $env:ANDROID_HOME
if (-not $sdk -or -not (Test-Path $sdk)) {
    foreach ($candidate in @("$env:LOCALAPPDATA\Android\Sdk", "C:\Android\Sdk", "D:\Android\Sdk")) {
        if (Test-Path $candidate) { $sdk = $candidate; break }
    }
}
if (-not $sdk -or -not (Test-Path $sdk)) {
    throw "Android SDK не найден. Установите его и задайте ANDROID_HOME. Нужны platform 37.1, build-tools 37.0.0, NDK 28.0.13004108."
}
$env:ANDROID_HOME = $sdk
$env:ANDROID_SDK_ROOT = $sdk

$ndk = Get-ChildItem (Join-Path $sdk "ndk") -Directory -ErrorAction SilentlyContinue | Select-Object -First 1
if ($ndk) { $env:ANDROID_NDK_HOME = $ndk.FullName }

# --- JDK 17 ---
if (-not $env:JAVA_HOME -or -not (Test-Path $env:JAVA_HOME)) {
    $jdk = Get-ChildItem "C:\Program Files\Eclipse Adoptium" -Directory -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -like "jdk-17*" } | Select-Object -First 1
    if ($jdk) { $env:JAVA_HOME = $jdk.FullName }
}
if ($env:JAVA_HOME) { $env:PATH = "$env:JAVA_HOME\bin;$env:PATH" }

Write-Host "project : $projectDir"
Write-Host "build   : $buildDir"
Write-Host "sdk     : $env:ANDROID_HOME"
Write-Host "java    : $env:JAVA_HOME"
Write-Host "task    : $Task"
Write-Host ""

Push-Location $buildDir
try {
    & ".\gradlew.bat" --init-script (Join-Path $buildDir "build-local.gradle") $Task
    if ($LASTEXITCODE -ne 0) { throw "Gradle завершился с кодом $LASTEXITCODE" }
} finally {
    Pop-Location
}

$base = $env:ASHVPN_BUILD_DIR
if (-not $base) { $base = Join-Path $env:TEMP "ashvpn-build" }
Write-Host ""
Write-Host "APK:"
Get-ChildItem $base -Recurse -Filter "*.apk" -ErrorAction SilentlyContinue |
    Sort-Object LastWriteTime -Descending | Select-Object -First 5 |
    ForEach-Object { "{0}  {1:N1} MB" -f $_.FullName, ($_.Length / 1MB) }
