$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$env:JAVA_TOOL_OPTIONS = '-Dfile.encoding=UTF-8'
if (-not $env:JAVA_HOME -or -not (Test-Path "$env:JAVA_HOME\bin\java.exe")) {
    $candidates = @("$env:ProgramFiles\Android\Android Studio\jbr", "${env:ProgramFiles(x86)}\Android\Android Studio\jbr")
    $javaHome = $candidates | Where-Object { Test-Path "$_\bin\java.exe" } | Select-Object -First 1
    if ($javaHome) { $env:JAVA_HOME = $javaHome }
    elseif (-not (Get-Command java.exe -ErrorAction SilentlyContinue)) { throw 'Install Android Studio with JDK 17 or 21, or set JAVA_HOME.' }
}
if (-not $env:ANDROID_HOME) {
    if ($env:ANDROID_SDK_ROOT) { $env:ANDROID_HOME=$env:ANDROID_SDK_ROOT }
    else { $env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk" }
}
if (-not (Test-Path "$env:ANDROID_HOME\platforms\android-35\android.jar")) {
    throw "Android SDK 35 not found at $env:ANDROID_HOME. In Android Studio > SDK Manager install Android 15 (API 35), then retry. If SDK is elsewhere set ANDROID_HOME."
}
$env:ANDROID_SDK_ROOT=$env:ANDROID_HOME
$cache = Join-Path $env:LOCALAPPDATA 'PGT-Gradle'
$gradle = Join-Path $cache 'gradle-8.9\bin\gradle.bat'
if (-not (Test-Path $gradle)) {
    New-Item -ItemType Directory -Force $cache | Out-Null
    $zip=Join-Path $cache 'gradle-8.9-bin.zip'
    $base='https://services.gradle.org/distributions/gradle-8.9-bin.zip'
    Write-Host 'Downloading official Gradle 8.9 (first build only)...'
    Invoke-WebRequest -Uri $base -OutFile $zip -UseBasicParsing
    $rawChecksum = (Invoke-WebRequest -Uri "$base.sha256" -UseBasicParsing).Content
    if ($rawChecksum -is [byte[]]) { $checksum = [Text.Encoding]::ASCII.GetString($rawChecksum).Trim() }
    else { $checksum = ([string]$rawChecksum).Trim() }
    if ($checksum -notmatch '^[0-9a-fA-F]{64}$') { throw 'Cannot verify Gradle checksum.' }
    if ((Get-FileHash $zip -Algorithm SHA256).Hash.ToLowerInvariant() -ne $checksum.ToLowerInvariant()) { Remove-Item $zip -Force; throw 'Gradle checksum mismatch.' }
    Expand-Archive -Path $zip -DestinationPath $cache -Force
    Remove-Item $zip -Force
}
Write-Host 'Building Personal Goal Tracker...'
& $gradle --no-daemon --project-dir $PSScriptRoot :app:assembleDebug
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
$apk=Join-Path $PSScriptRoot 'app\build\outputs\apk\debug\app-debug.apk'
if (-not (Test-Path $apk)) { throw 'APK missing after build.' }
Copy-Item $apk (Join-Path $PSScriptRoot 'PersonalGoalTracker.apk') -Force
Write-Host "APK: $PSScriptRoot\PersonalGoalTracker.apk"
