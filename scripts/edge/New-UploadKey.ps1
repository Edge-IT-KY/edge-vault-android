<#
.SYNOPSIS
  Creates the Edge IT Vault Google Play upload key and stores it as GitHub repository secrets.

.DESCRIPTION
  Run once, on Jeff's PC, from any folder:

      powershell -ExecutionPolicy Bypass -File scripts\edge\New-UploadKey.ps1

  What it does:
    1. Asks for a new key password (shows one * per character typed), twice.
    2. Creates an RSA 4096 upload keystore (PKCS12, valid 30 years) OUTSIDE the repo,
       by default in %USERPROFILE%\EdgeIT-Keys\edge-vault-upload.jks.
    3. Exports the public upload certificate (edge-vault-upload-cert.pem) next to it.
       Google Play support asks for this file if the upload key ever has to be reset.
    4. Sets the four repository secrets the release workflow needs, through the GitHub CLI:
       EDGE_UPLOAD_KEYSTORE_B64, EDGE_UPLOAD_KEYSTORE_PASSWORD, EDGE_UPLOAD_KEY_ALIAS,
       EDGE_UPLOAD_KEY_PASSWORD. Values go to gh on stdin, never on the command line.

  Afterwards: save the .jks file and the password as an item in the Edge IT vault (attach the
  file), and keep one offline copy. Never commit the keystore or the password.

  Needs: a JDK keytool (Android Studio's bundled JBR works) and the GitHub CLI (gh), signed in
  with access to Edge-IT-KY/edge-vault-android.
#>
[CmdletBinding()]
param(
    [string]$Repo = 'Edge-IT-KY/edge-vault-android',
    [string]$OutDir = (Join-Path $env:USERPROFILE 'EdgeIT-Keys'),
    [string]$Alias = 'edge-upload'
)
$ErrorActionPreference = 'Stop'

function Read-MaskedPassword([string]$Prompt) {
    # Shows one * per character so you can see how much you have typed.
    Write-Host -NoNewline "${Prompt}: "
    $sb = New-Object System.Text.StringBuilder
    while ($true) {
        $k = [Console]::ReadKey($true)
        if ($k.Key -eq 'Enter') { Write-Host ''; break }
        if ($k.Key -eq 'Backspace') {
            if ($sb.Length -gt 0) { [void]$sb.Remove($sb.Length - 1, 1); Write-Host -NoNewline "`b `b" }
            continue
        }
        if ([char]::IsControl($k.KeyChar)) { continue }
        [void]$sb.Append($k.KeyChar)
        Write-Host -NoNewline '*'
    }
    return $sb.ToString()
}

function Find-Keytool {
    $candidates = @()
    if ($env:JAVA_HOME) { $candidates += Join-Path $env:JAVA_HOME 'bin\keytool.exe' }
    $candidates += 'C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe'
    $candidates += Get-ChildItem 'C:\Program Files\Eclipse Adoptium', 'C:\Program Files\Microsoft', 'C:\Program Files\Java' `
        -Filter keytool.exe -Recurse -ErrorAction SilentlyContinue | Select-Object -ExpandProperty FullName
    $onPath = Get-Command keytool -ErrorAction SilentlyContinue
    if ($onPath) { $candidates = @($onPath.Source) + $candidates }
    foreach ($c in $candidates) { if ($c -and (Test-Path $c)) { return $c } }
    throw "keytool not found. Install a JDK with:  winget install Microsoft.OpenJDK.21  then run this script again."
}

# --- checks -------------------------------------------------------------------------------
$keytool = Find-Keytool
Write-Host "Using keytool: $keytool"
if (-not (Get-Command gh -ErrorAction SilentlyContinue)) {
    throw "GitHub CLI not found. Install with:  winget install GitHub.cli  then run:  gh auth login"
}
gh repo view $Repo --json name | Out-Null
if ($LASTEXITCODE -ne 0) { throw "gh cannot see $Repo. Run 'gh auth login' with an account that has access." }

New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
$jks = Join-Path $OutDir 'edge-vault-upload.jks'
$pem = Join-Path $OutDir 'edge-vault-upload-cert.pem'
if (Test-Path $jks) {
    throw "$jks already exists. Use the existing key, or move it away first if you really want a new one."
}

# --- password -----------------------------------------------------------------------------
while ($true) {
    $pw1 = Read-MaskedPassword 'New upload key password (at least 12 characters)'
    if ($pw1.Length -lt 12) { Write-Host 'Too short, try again.' -ForegroundColor Yellow; continue }
    $pw2 = Read-MaskedPassword 'Type it again'
    if ($pw1 -ceq $pw2) { break }
    Write-Host 'The two entries do not match, try again.' -ForegroundColor Yellow
}

# --- create key ---------------------------------------------------------------------------
# keytool reads the password from an environment variable, so it never appears in a process list.
$env:EDGE_KS_PW = $pw1
try {
    & $keytool -genkeypair -v `
        -keystore $jks -storetype PKCS12 `
        -alias $Alias -keyalg RSA -keysize 4096 -validity 10950 `
        -dname 'CN=Edge IT Vault, O=Edge IT LLC, L=Louisville, ST=Kentucky, C=US' `
        -storepass:env EDGE_KS_PW -keypass:env EDGE_KS_PW | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'keytool could not create the keystore.' }

    & $keytool -exportcert -rfc -keystore $jks -alias $Alias -storepass:env EDGE_KS_PW -file $pem | Out-Null
    & $keytool -list -v -keystore $jks -alias $Alias -storepass:env EDGE_KS_PW |
        Select-String 'SHA256:' | ForEach-Object { Write-Host "Upload key fingerprint $($_.Line.Trim())" }
}
finally {
    Remove-Item Env:\EDGE_KS_PW -ErrorAction SilentlyContinue
}

# --- GitHub secrets -----------------------------------------------------------------------
$b64 = [Convert]::ToBase64String([IO.File]::ReadAllBytes($jks))
$secrets = [ordered]@{
    EDGE_UPLOAD_KEYSTORE_B64      = $b64
    EDGE_UPLOAD_KEYSTORE_PASSWORD = $pw1
    EDGE_UPLOAD_KEY_ALIAS         = $Alias
    EDGE_UPLOAD_KEY_PASSWORD      = $pw1   # PKCS12 keystores use one password for store and key
}
foreach ($name in $secrets.Keys) {
    $secrets[$name] | gh secret set $name --repo $Repo
    if ($LASTEXITCODE -ne 0) { throw "Could not set secret $name." }
    Write-Host "Set secret $name"
}
$pw1 = $null; $pw2 = $null; $b64 = $null; $secrets = $null

Write-Host ''
Write-Host 'Done.' -ForegroundColor Green
Write-Host "  Keystore:    $jks"
Write-Host "  Certificate: $pem"
Write-Host 'Next: save the keystore file and its password as an item in the Edge IT vault, and keep one offline copy.'
Write-Host 'Then run the "Release build" workflow (Actions tab) or push a tag like v0.2.0.'
