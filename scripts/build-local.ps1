# 本机一键构建（Windows / PowerShell 5.1+）
# 用法：
#   powershell -File scripts\build-local.ps1                 # debug APK
#   powershell -File scripts\build-local.ps1 -Task assembleRelease -VersionName 3.26.120600
#   powershell -File scripts\build-local.ps1 -Task clean
param(
    [ValidateSet('assembleDebug', 'assembleBeta', 'assembleRelease', 'clean', 'lintAppDebug')]
    [string]$Task = 'assembleDebug',
    [string]$VersionName,
    [string]$Keystore,
    [string]$KeystorePassword,
    [string]$KeyAlias,
    [string]$KeyPassword,
    [string]$Sdk = 'D:\Android\Sdk',
    [string]$GradleHome = 'D:\Android\gradle-home'
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

# --- 工具链定位（winget 装的默认路径） ---
$jdk = 'C:\Program Files\Microsoft\jdk-17.0.21.103-hotspot'
if (-not (Test-Path $jdk)) {
    $cand = Get-ChildItem 'C:\Program Files\Microsoft' -Directory -Filter 'jdk-17*' | Sort-Object Name -Descending | Select-Object -First 1
    if ($cand) { $jdk = $cand.FullName } else { throw '找不到 JDK 17，先执行: winget install --id Microsoft.OpenJDK.17 -e' }
}
$env:JAVA_HOME = $jdk
$env:Path = "$jdk\bin;C:\Program Files\Git\cmd;$env:Path"
$env:GRADLE_USER_HOME = $GradleHome
$env:ANDROID_HOME = $Sdk
$env:ANDROID_SDK_ROOT = $Sdk

if (-not (Test-Path "$Sdk\platforms\android-36")) { throw "缺少 platforms\android-36，先跑 D:\Android\setup-sdk2.ps1" }
if (-not (Test-Path "$Sdk\build-tools\35.0.0")) { throw "缺少 build-tools 35.0.0（AGP 8.13.2 默认使用）" }

# --- local.properties ---
$lp = Join-Path $root 'local.properties'
"sdk.dir=$($Sdk -replace '\\','\\')" | Set-Content -Path $lp -Encoding ASCII

# --- 镜像 init 脚本自检（maven.google.com 不通时必须存在） ---
$mirror = Join-Path $GradleHome 'init.d\aliyun-mirror.gradle'
if (-not (Test-Path $mirror)) {
    Write-Warning "未发现镜像配置 $mirror；若依赖下载失败，请参考 docs\MAINTENANCE.md 第 3 节"
}

$args = @(":$Task", '--no-daemon', '-PskipVitalLint=true')
if ($VersionName) { $args += "-PVERSION_NAME=$VersionName" }
if ($Keystore) {
    $args += @(
        "-PRELEASE_STORE_FILE=$Keystore",
        "-PRELEASE_STORE_PASSWORD=$KeystorePassword",
        "-PRELEASE_KEY_ALIAS=$KeyAlias",
        "-PRELEASE_KEY_PASSWORD=$KeyPassword"
    )
}

Write-Host "JDK      : $jdk"
Write-Host "SDK      : $Sdk"
Write-Host "Gradle   : $GradleHome"
Write-Host "Task     : $Task"
Write-Host ('=' * 60)

& (Join-Path $root 'gradlew.bat') @args
$code = $LASTEXITCODE

Write-Host ('=' * 60)
if ($code -eq 0) {
    Get-ChildItem 'app\build\outputs\apk' -Recurse -Filter *.apk |
        Select-Object FullName, @{n = 'MB'; e = { [math]::Round($_.Length / 1MB, 1) } }, LastWriteTime |
        Format-Table -AutoSize
} else {
    Write-Host "BUILD FAILED, exit=$code"
}
exit $code
