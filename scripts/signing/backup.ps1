#Requires -Version 7.4
[CmdletBinding(DefaultParameterSetName='Check')]
param(
    [Parameter(ParameterSetName='Init',Mandatory)][switch]$Init,
    [Parameter(ParameterSetName='Create',Mandatory)][switch]$Create,
    [Parameter(ParameterSetName='Check')][switch]$Check,
    [Parameter(ParameterSetName='Restore',Mandatory)][switch]$Restore,
    [Parameter(ParameterSetName='Show',Mandatory)][switch]$ShowRecoveryCode
)
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/vault.ps1"
. "$PSScriptRoot/archive.ps1"
$project = (Resolve-Path -LiteralPath "$PSScriptRoot/../..").Path
$vault = Initialize-SigningDirectory $project
$folder = "$vault/android"
$backup = "$vault/backup"
$archive = "$backup/leafnote-mobile-recovery.zip.gpg"
$passFile = "$backup/recovery.dpapi"
if ($Init) { Write-Host "Private directory ready · $vault"; return }
if ($ShowRecoveryCode) {
    if ((Read-Host '仅限本人在私密窗口查看，关闭截图、共享和转录。确认请输入 SHOW') -ceq 'SHOW') {
        Write-Host (Read-ProtectedText $passFile)
    }
    return
}
if ($Restore -and (Test-Path -LiteralPath $folder)) { throw 'The destination already exists. Existing keys are never replaced.' }
if ($Create -and (Test-Path -LiteralPath $archive)) { throw 'Keep the existing archive and code offline before making another backup.' }
$code = if (Test-Path -LiteralPath $passFile) {
    Read-ProtectedText $passFile
} elseif ($Restore) {
    $inputCode = Read-Host '输入离线保存的恢复码，输入时隐藏' -AsSecureString
    try { [Net.NetworkCredential]::new('local', $inputCode).Password.Trim() } finally { $inputCode.Dispose() }
} elseif ($Create) {
    [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
} else { throw 'Missing local recovery code.' }
if ($code -cnotmatch '^[0-9A-F]{64}$') { throw 'Check the recovery code.' }

$names = @('release.p12', 'certificate.der', 'certificate.sha256', 'alias.txt', 'password.txt')
$public = (Get-Content -LiteralPath "$PSScriptRoot/android.sha256" -Raw).Trim()
$ring = "$backup/gpg"
$null = [IO.Directory]::CreateDirectory($ring)
$files = @{}
try {
    if ($Create) {
        $password = Read-ProtectedText "$folder/password.dpapi"
        foreach ($name in $names) {
            $files[$name] = switch ($name) {
                'password.txt' { ,([Text.Encoding]::UTF8.GetBytes($password)) }
                default { ,([IO.File]::ReadAllBytes("$folder/$name")) }
            }
        }
        if (!(Test-Path -LiteralPath $passFile)) { Save-ProtectedText $passFile $code }
        Write-SigningBackup $archive $ring $code $files
        foreach ($bytes in $files.Values) { [Array]::Clear($bytes) }
    }
    $files = Read-SigningBackup $archive $ring $code $names
    $password = [Text.Encoding]::UTF8.GetString($files['password.txt'])
    if (!$password) { throw 'Missing signing password.' }
    $hash = [Convert]::ToHexString([Security.Cryptography.SHA256]::HashData($files['certificate.der']))
    if ($public -notmatch '^[0-9a-f]{64}$' -or $hash -ine $public -or
        [Text.Encoding]::UTF8.GetString($files['certificate.sha256']).Trim() -ine $public -or
        [Text.Encoding]::UTF8.GetString($files['alias.txt']).Trim() -cne 'leafnote-release') {
        throw 'Unexpected Android signing certificate or alias.'
    }
    $cert = [Security.Cryptography.X509Certificates.X509Certificate2]::new(
        $files['release.p12'], $password, [Security.Cryptography.X509Certificates.X509KeyStorageFlags]::EphemeralKeySet)
    try {
        if (!$cert.HasPrivateKey -or $cert.GetCertHashString('SHA256') -ine $public) {
            throw 'The signing key does not belong to this app.'
        }
    } finally { $cert.Dispose() }
    if ($Restore) {
        $null = [IO.Directory]::CreateDirectory($folder)

        foreach ($name in $names) {
            if ($name -eq 'password.txt' -or $name -eq 'private.asc') { continue }
            $dest = if ($name -eq 'revoke.rev') { "$folder/openpgp-revocs.d/$public.rev" } else { "$folder/$name" }
            Write-SigningBytes $dest $files[$name]
        }
        Save-ProtectedText "$folder/password.dpapi" $password
        if (!(Test-Path -LiteralPath $passFile)) { Save-ProtectedText $passFile $code }
    }
    if ($password -cne (Read-ProtectedText "$folder/password.dpapi")) { throw 'The protected password changed.' }
    foreach ($name in $names) {
        if ($name -eq 'password.txt' -or $name -eq 'private.asc') { continue }
        $path = if ($name -eq 'revoke.rev') { "$folder/openpgp-revocs.d/$public.rev" } else { "$folder/$name" }
        $hash = [Convert]::ToHexString([Security.Cryptography.SHA256]::HashData($files[$name]))
        if ($hash -cne (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash) { throw "Mismatch · $name" }
    }

    Write-Host "Verified leafnote-mobile · $($files.Count) protected backup entries · $archive"
} finally {
    foreach ($bytes in $files.Values) { [Array]::Clear($bytes) }
    $password = $code = $null
}
