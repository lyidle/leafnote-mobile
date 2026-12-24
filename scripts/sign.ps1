#Requires -Version 7.4
[CmdletBinding()]
param(
    [string]$SigningHome = $env:APP_SIGNING_HOME,
    [string]$BuildTools = '35.0.0',
    [string]$UnsignedPath,
    [string]$OutputDirectory,
    [switch]$VerifyOnly
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$application = 'LeafNote'
if (!$OutputDirectory) { $OutputDirectory = Join-Path $root 'dist' }
if (!$UnsignedPath) { $UnsignedPath = Join-Path $root 'androidApp/build/outputs/apk/release/androidApp-release-unsigned.apk' }
$target = Join-Path $OutputDirectory "$application-Android-universal.apk"
$expected = (Get-Content -LiteralPath "$PSScriptRoot/signing/android.sha256" -Raw).Trim()
if ($expected -notmatch '^[0-9a-f]{64}$') { throw 'Invalid Android signer fingerprint' }
$sdk = $env:ANDROID_HOME ?? $env:ANDROID_SDK_ROOT
if (!$sdk -or $BuildTools -notmatch '^[0-9]+\.[0-9]+\.[0-9]+$') { throw 'Set ANDROID_HOME and a valid Build Tools version.' }
$tools = Join-Path $sdk "build-tools/$BuildTools"
$jar = (Resolve-Path -LiteralPath "$tools/lib/apksigner.jar").Path
$java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin/java' } else { 'java' }
$align = Join-Path $tools 'zipalign'

function Assert-SignedApk([string]$Path) {
    & $align -c -P 16 4 $Path
    if ($LASTEXITCODE) { throw 'APK alignment failed' }
    $info = & $java -jar $jar verify --verbose --print-certs $Path
    if ($LASTEXITCODE) { throw 'APK signature verification failed' }
    $report = $info -join [char]10
    if ($report -notmatch 'Verified using v2 scheme [^\n]*: true' -or
        $report -notmatch 'Verified using v3 scheme [^\n]*: true' -or
        $report -notmatch 'Number of signers: 1\b' -or
        $report -notmatch 'Signer #1 certificate SHA-256 digest: ([a-f0-9]{64})\b' -or
        $Matches[1] -ine $expected) { throw 'Please check the release certificate and signing schemes' }
    Write-Host "Verified $application APK v2 + v3, certificate SHA-256 $expected"
}

if ($VerifyOnly) {
    Assert-SignedApk $target
    return
}
if (!$SigningHome) { $SigningHome = Join-Path $root 'local/signing' }
$directory = Join-Path $SigningHome 'android'
$store = (Resolve-Path -LiteralPath "$directory/release.p12").Path
$alias = (Get-Content -LiteralPath "$directory/alias.txt" -Raw).Trim()
$inputFile = (Resolve-Path -LiteralPath $UnsignedPath).Path
if ($alias -notmatch '^[a-z0-9_-]+$') { throw 'Invalid key alias' }
& $align -c -P 16 4 $inputFile
if ($LASTEXITCODE) { throw 'Input APK must already be aligned' }
[void][IO.Directory]::CreateDirectory($OutputDirectory)
if ((Get-Item -LiteralPath $OutputDirectory -Force).Attributes -band [IO.FileAttributes]::ReparsePoint) { throw 'Refusing a redirected output directory' }
$stage = Join-Path $OutputDirectory ('.' + [guid]::NewGuid().ToString('N') + '.apk')
$start = [Diagnostics.ProcessStartInfo]::new((Get-Command $java -CommandType Application | Select-Object -First 1).Source)
$start.UseShellExecute = $false
$start.CreateNoWindow = $true
$secret = $env:ANDROID_RELEASE_PASSWORD
if (!$secret -and $IsWindows) {
    $blob = [IO.File]::ReadAllBytes("$directory/password.dpapi")
    $bytes = [Security.Cryptography.ProtectedData]::Unprotect($blob, $null, 'CurrentUser')
    try { $secret = [Text.Encoding]::UTF8.GetString($bytes) } finally { [Array]::Clear($bytes) }
}
if (!$secret) { throw 'Supply ANDROID_RELEASE_PASSWORD in the signing environment.' }
$start.Environment['ANDROID_RELEASE_PASSWORD'] = $secret
$secret = $null
foreach ($item in @('-jar', $jar, 'sign', '--ks', $store, '--ks-type', 'PKCS12', '--ks-key-alias', $alias,
    '--ks-pass', 'env:ANDROID_RELEASE_PASSWORD', '--key-pass', 'env:ANDROID_RELEASE_PASSWORD',
    '--v2-signing-enabled', 'true', '--v3-signing-enabled', 'true', '--v4-signing-enabled', 'false',
    '--out', $stage, $inputFile)) { $start.ArgumentList.Add($item) }
try {
    $process = [Diagnostics.Process]::Start($start)
    try {
        $process.WaitForExit()
        if ($process.ExitCode) { throw 'Android release signing failed' }
    } finally { $process.Dispose() }
    Assert-SignedApk $stage
    [IO.File]::Move($stage, $target, $true)
    Get-Item -LiteralPath $target | Select-Object Name, Length
} finally {
    [void]$start.Environment.Remove('ANDROID_RELEASE_PASSWORD')
    if ([IO.File]::Exists($stage)) { [IO.File]::Delete($stage) }
}
