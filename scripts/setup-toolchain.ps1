$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'

$root = 'D:\InfoGuard\.toolchain'
$dl   = Join-Path $root 'downloads'
New-Item -ItemType Directory -Force -Path $root, $dl | Out-Null
$node = (Get-Command node -ErrorAction Stop).Source

function Get-RemoteFile([string]$url, [string]$dest) {
    if (Test-Path $dest) { Write-Host "skip $dest"; return }
    Write-Host "downloading $url"
    $script = Join-Path $env:TEMP ("dl_" + [guid]::NewGuid().ToString('N') + ".cjs")
    @'
const fs = require('fs');
const { pipeline } = require('stream/promises');
const { Readable } = require('stream');
(async () => {
  const [url, dest] = process.argv.slice(2);
  const r = await fetch(url);
  if (!r.ok) throw new Error('HTTP ' + r.status);
  await pipeline(Readable.fromWeb(r.body), fs.createWriteStream(dest));
  console.log('saved ' + dest);
})().catch(e => { console.error(e); process.exit(1); });
'@ | Set-Content -Path $script -Encoding UTF8
    & $node $script $url $dest
    if ($LASTEXITCODE -ne 0) { throw "download failed: $url" }
    Remove-Item $script -Force
}

Get-RemoteFile 'https://aka.ms/download-jdk/microsoft-jdk-17-windows-x64.zip' (Join-Path $dl 'jdk17.zip')
Get-RemoteFile 'https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip' (Join-Path $dl 'cmdline-tools.zip')
Get-RemoteFile 'https://services.gradle.org/distributions/gradle-8.9-bin.zip' (Join-Path $dl 'gradle.zip')

Write-Host 'extracting JDK...'
if (-not (Test-Path (Join-Path $root 'jdk\bin\java.exe'))) {
    $tmp = Join-Path $root '_jdk'
    Remove-Item $tmp -Recurse -Force -ErrorAction SilentlyContinue
    New-Item -ItemType Directory -Force $tmp | Out-Null
    tar -xf (Join-Path $dl 'jdk17.zip') -C $tmp
    $d = Get-ChildItem $tmp -Directory | Select-Object -First 1
    Move-Item $d.FullName (Join-Path $root 'jdk')
    Remove-Item $tmp -Recurse -Force -ErrorAction SilentlyContinue
}

Write-Host 'extracting cmdline-tools...'
$sdk = Join-Path $root 'android-sdk'
if (-not (Test-Path (Join-Path $sdk 'cmdline-tools\latest\bin\sdkmanager.bat'))) {
    $tmp = Join-Path $root '_cmdline'
    Remove-Item $tmp -Recurse -Force -ErrorAction SilentlyContinue
    New-Item -ItemType Directory -Force $tmp | Out-Null
    tar -xf (Join-Path $dl 'cmdline-tools.zip') -C $tmp
    New-Item -ItemType Directory -Force (Join-Path $sdk 'cmdline-tools') | Out-Null
    Move-Item (Join-Path $tmp 'cmdline-tools') (Join-Path $sdk 'cmdline-tools\latest')
    Remove-Item $tmp -Recurse -Force -ErrorAction SilentlyContinue
}

Write-Host 'extracting Gradle...'
if (-not (Test-Path (Join-Path $root 'gradle\bin\gradle.bat'))) {
    $tmp = Join-Path $root '_gradle'
    Remove-Item $tmp -Recurse -Force -ErrorAction SilentlyContinue
    New-Item -ItemType Directory -Force $tmp | Out-Null
    tar -xf (Join-Path $dl 'gradle.zip') -C $tmp
    $d = Get-ChildItem $tmp -Directory | Select-Object -First 1
    Move-Item $d.FullName (Join-Path $root 'gradle')
    Remove-Item $tmp -Recurse -Force -ErrorAction SilentlyContinue
}

$env:JAVA_HOME = Join-Path $root 'jdk'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
$sdkmanager = Join-Path $sdk 'cmdline-tools\latest\bin\sdkmanager.bat'

Write-Host 'accepting licenses...'
1..40 | ForEach-Object { 'y' } | & $sdkmanager --sdk_root="$sdk" --licenses 2>&1 | Out-Null

Write-Host 'installing sdk packages...'
& $sdkmanager --sdk_root="$sdk" 'platform-tools' 'platforms;android-35' 'build-tools;35.0.0' 2>&1 | Select-Object -Last 8

Write-Host '--- versions ---'
& "$env:JAVA_HOME\bin\java.exe" -version 2>&1
& (Join-Path $sdk 'platform-tools\adb.exe') version 2>&1 | Select-Object -First 1
& (Join-Path $root 'gradle\bin\gradle.bat') -v 2>&1 | Select-Object -First 8
Write-Host 'TOOLCHAIN_READY'
