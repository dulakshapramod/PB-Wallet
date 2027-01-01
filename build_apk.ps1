$ErrorActionPreference = "Stop"
$Host.UI.RawUI.WindowTitle = "PB Wallet - Android APK Builder"

$ProjectDir = $PSScriptRoot
$ToolsDir   = Join-Path $ProjectDir ".tools"
$JdkDir     = Join-Path $ToolsDir "jdk17"
$GradleDir  = Join-Path $ToolsDir "gradle-8.9"
$SdkDir     = Join-Path $ToolsDir "android-sdk"

New-Item -ItemType Directory -Force -Path $ToolsDir | Out-Null
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

function Write-Step([string]$msg) {
    Write-Host ""
    Write-Host "==========================================================" -ForegroundColor DarkCyan
    Write-Host "  $msg" -ForegroundColor Cyan
    Write-Host "==========================================================" -ForegroundColor DarkCyan
}

function Download-File([string]$url, [string]$outFile, [string]$label) {
    Write-Host "Downloading $label ..." -ForegroundColor Yellow
    if (Get-Command curl.exe -ErrorAction SilentlyContinue) {
        & curl.exe -L --fail --progress-bar -o $outFile $url
        if ($LASTEXITCODE -ne 0) {
            throw "Failed to download $label (curl exit code $LASTEXITCODE)"
        }
    } else {
        $ProgressPreference = 'Continue'
        Invoke-WebRequest -Uri $url -OutFile $outFile -UseBasicParsing
    }
}

# 1. JDK 17
Write-Step "[1/4] Checking Java JDK 17..."
$javaExe = Get-ChildItem -Path $JdkDir -Filter "java.exe" -Recurse -ErrorAction SilentlyContinue |
    Where-Object { $_.DirectoryName -match "\\bin$" } |
    Select-Object -First 1

if (-not $javaExe) {
    $jdkZip = Join-Path $ToolsDir "jdk17.zip"
    Download-File `
        -url "https://api.adoptium.net/v3/binary/latest/17/ga/windows/x64/jdk/hotspot/normal/eclipse" `
        -outFile $jdkZip `
        -label "Eclipse Temurin JDK 17 (~190 MB)"

    Write-Host "Extracting JDK 17..." -ForegroundColor Yellow
    if (Test-Path $JdkDir) { Remove-Item -Recurse -Force $JdkDir }
    New-Item -ItemType Directory -Force -Path $JdkDir | Out-Null
    Expand-Archive -Path $jdkZip -DestinationPath $JdkDir -Force
    Remove-Item -Force $jdkZip

    $javaExe = Get-ChildItem -Path $JdkDir -Filter "java.exe" -Recurse |
        Where-Object { $_.DirectoryName -match "\\bin$" } |
        Select-Object -First 1
}

if (-not $javaExe) { throw "JDK 17 java.exe not found after extraction!" }
$env:JAVA_HOME = Split-Path -Parent (Split-Path -Parent $javaExe.FullName)
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
Write-Host "JAVA_HOME = $env:JAVA_HOME" -ForegroundColor Green

# 2. Gradle 8.9
Write-Step "[2/4] Checking Gradle 8.9..."
$gradleBat = Join-Path $GradleDir "bin\gradle.bat"
if (-not (Test-Path $gradleBat)) {
    $gradleZip = Join-Path $ToolsDir "gradle-8.9-bin.zip"
    Download-File `
        -url "https://services.gradle.org/distributions/gradle-8.9-bin.zip" `
        -outFile $gradleZip `
        -label "Gradle 8.9 (~135 MB)"

    Write-Host "Extracting Gradle 8.9..." -ForegroundColor Yellow
    Expand-Archive -Path $gradleZip -DestinationPath $ToolsDir -Force
    Remove-Item -Force $gradleZip
}
if (-not (Test-Path $gradleBat)) { throw "gradle.bat not found after extraction!" }
$env:PATH = "$(Join-Path $GradleDir 'bin');$env:PATH"
Write-Host "Gradle ready: $gradleBat" -ForegroundColor Green

# 3. Android SDK Command-Line Tools
Write-Step "[3/4] Checking Android SDK (API 35)..."
$sdkManager = Join-Path $SdkDir "cmdline-tools\latest\bin\sdkmanager.bat"
if (-not (Test-Path $sdkManager)) {
    $cmdlineZip = Join-Path $ToolsDir "cmdline-tools.zip"
    Download-File `
        -url "https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip" `
        -outFile $cmdlineZip `
        -label "Android Command-Line Tools (~130 MB)"

    Write-Host "Extracting Android Command-Line Tools..." -ForegroundColor Yellow
    $tempExtract = Join-Path $ToolsDir "cmdline_tmp"
    if (Test-Path $tempExtract) { Remove-Item -Recurse -Force $tempExtract }
    Expand-Archive -Path $cmdlineZip -DestinationPath $tempExtract -Force
    Remove-Item -Force $cmdlineZip

    $targetLatest = Join-Path $SdkDir "cmdline-tools\latest"
    New-Item -ItemType Directory -Force -Path (Split-Path -Parent $targetLatest) | Out-Null
    if (Test-Path $targetLatest) { Remove-Item -Recurse -Force $targetLatest }
    Move-Item -Path (Join-Path $tempExtract "cmdline-tools") -Destination $targetLatest
    Remove-Item -Recurse -Force $tempExtract
}

$env:ANDROID_HOME = $SdkDir
$env:ANDROID_SDK_ROOT = $SdkDir
$env:PATH = "$SdkDir\cmdline-tools\latest\bin;$SdkDir\platform-tools;$env:PATH"

$platformJar = Join-Path $SdkDir "platforms\android-35\android.jar"
$buildToolsDir = Join-Path $SdkDir "build-tools\35.0.0"

if (-not (Test-Path $platformJar) -or -not (Test-Path $buildToolsDir)) {
    Write-Host "Accepting Android SDK licenses..." -ForegroundColor Yellow
    ("y`n" * 15) | & $sdkManager "--sdk_root=$SdkDir" --licenses | Out-Null

    Write-Host "Installing platform-tools, android-35, build-tools;35.0.0 ..." -ForegroundColor Yellow
    & $sdkManager "--sdk_root=$SdkDir" "platform-tools" "platforms;android-35" "build-tools;35.0.0"
    if ($LASTEXITCODE -ne 0) {
        throw "sdkmanager failed with exit code $LASTEXITCODE"
    }
}

# Write local.properties so Gradle finds the SDK
$escapedSdk = $SdkDir.Replace("\", "\\").Replace(":", "\:")
Set-Content -Path (Join-Path $ProjectDir "local.properties") -Value "sdk.dir=$escapedSdk" -Encoding ASCII
Write-Host "Android SDK ready: $SdkDir" -ForegroundColor Green

# 4. Build Debug APK
Write-Step "[4/4] Building PB Wallet Debug APK... (palaweni para Tikak wela yai)"
Set-Location $ProjectDir
& $gradleBat assembleDebug --stacktrace
if ($LASTEXITCODE -ne 0) {
    Write-Host ""
    Write-Host "BUILD FAILED! Uda thiyena error eka screenshot ekak aran mata ewanna." -ForegroundColor Red
    exit $LASTEXITCODE
}

$apkPath = Join-Path $ProjectDir "app\build\outputs\apk\debug\app-debug.apk"
if (Test-Path $apkPath) {
    Write-Host ""
    Write-Host "==========================================================" -ForegroundColor Green
    Write-Host "  BUILD SUCCESS! APK eka hadila iwarai!" -ForegroundColor Green
    Write-Host "  Path: $apkPath" -ForegroundColor White
    Write-Host "==========================================================" -ForegroundColor Green
    Start-Process "explorer.exe" -ArgumentList "/select,`"$apkPath`""
} else {
    Write-Host "Build finished, eth APK eka hoyaganna bari una: $apkPath" -ForegroundColor Yellow
}
