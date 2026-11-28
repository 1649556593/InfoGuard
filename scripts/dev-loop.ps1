param(
    [string]$Serial = "",
    [int]$PollSeconds = 2
)

$ErrorActionPreference = "Continue"
$root = Split-Path -Parent $PSScriptRoot
$env:JAVA_HOME = Join-Path $root ".toolchain\jdk"
$env:ANDROID_HOME = Join-Path $root ".toolchain\android-sdk"
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
$env:ANDROID_USER_HOME = Join-Path $root ".toolchain\android-home"
$env:GRADLE_USER_HOME = Join-Path $root ".gradle"
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"

$adb = Join-Path $env:ANDROID_HOME "platform-tools\adb.exe"
$gradle = Join-Path $root ".toolchain\gradle\bin\gradle.bat"
$apk = Join-Path $root "app\build\outputs\apk\debug\app-debug.apk"

$watch = @(
    (Join-Path $root "app\src"),
    (Join-Path $root "app\build.gradle.kts"),
    (Join-Path $root "settings.gradle.kts"),
    (Join-Path $root "gradle.properties")
)

function Invoke-Adb {
    param([string[]]$Arguments)
    if ($Serial) { & $adb -s $Serial @Arguments } else { & $adb @Arguments }
}

function Get-Stamp {
    $items = Get-ChildItem -Path $watch -Recurse -File -ErrorAction SilentlyContinue
    if (-not $items) { return [datetime]::MinValue }
    return ($items | Measure-Object -Property LastWriteTime -Maximum).Maximum
}

function Deploy {
    Write-Host "[dev-loop] building..."
    & $gradle -p $root assembleDebug --no-daemon --no-watch-fs --console=plain
    if ($LASTEXITCODE -ne 0) {
        Write-Host "[dev-loop] build failed, waiting for next change"
        return
    }
    Write-Host "[dev-loop] installing..."
    Invoke-Adb @("install", "-r", $apk)
    if ($LASTEXITCODE -ne 0) {
        Write-Host "[dev-loop] install failed (device offline / unauthorized?)"
        return
    }
    Invoke-Adb @("shell", "am", "force-stop", "com.infoguard.app") | Out-Null
    Invoke-Adb @("shell", "am", "start", "-n", "com.infoguard.app/.MainActivity") | Out-Null
    Write-Host "[dev-loop] deployed at $(Get-Date -Format 'HH:mm:ss')"
}

Write-Host "[dev-loop] check device..."
& $adb devices
if (-not $Serial) {
    $count = (& $adb devices | Select-String "device$").Count
    if ($count -ne 1) {
        Write-Host "[dev-loop] need exactly one device. Pass -Serial <id> if multiple."
        if ($count -eq 0) {
            Write-Host "[dev-loop] no device. Enable USB debugging or wireless debugging and retry."
            exit 1
        }
    }
}

$last = Get-Stamp
Deploy

while ($true) {
    Start-Sleep -Seconds $PollSeconds
    $now = Get-Stamp
    if ($now -gt $last) {
        $last = $now
        Start-Sleep -Seconds 1
        Deploy
        $last = Get-Stamp
    }
}
