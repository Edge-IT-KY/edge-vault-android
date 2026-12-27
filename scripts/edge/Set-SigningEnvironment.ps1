<#
.SYNOPSIS
  Keeps the Edge IT Vault upload key in the GitHub Environment "signing", usable only from main and v* tags.

.DESCRIPTION
  Run on the PC that has the EXISTING upload keystore. It never creates a new key.

      powershell -ExecutionPolicy Bypass -File scripts\edge\Set-SigningEnvironment.ps1

  What it does:
    1. Asks for the key password (one * per character) and checks that it opens the keystore.
    2. Creates the environment and limits it to the branch main and tags v*.
    3. Stores the four signing secrets in the environment. Values go to gh on stdin, never on the command line.
    4. Asks before removing the repository-wide copies of those secrets.
    5. Starts a Build of main, which shows that signing still works.

  Needs: a JDK keytool and the GitHub CLI (gh), signed in as an admin of the repository.
#>
[CmdletBinding()]
param(
    [string]$Repo = 'Edge-IT-KY/edge-vault-android',
    [string]$Jks = (Join-Path $env:USERPROFILE 'EdgeIT-Keys/edge-vault-upload.jks'),
    [string]$Alias = 'edge-upload'
)
$ErrorActionPreference = 'Stop'
$envName = 'signing'

function Read-MaskedPassword([string]$Prompt) {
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
    $onPath = Get-Command keytool -ErrorAction SilentlyContinue
    if ($onPath) { return $onPath.Source }
    $candidates = @()
    if ($env:JAVA_HOME) { $candidates += Join-Path $env:JAVA_HOME 'bin\keytool.exe' }
    $candidates += 'C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe'
    $candidates += Get-ChildItem 'C:\Program Files\Eclipse Adoptium', 'C:\Program Files\Microsoft', 'C:\Program Files\Java' `
        -Filter keytool.exe -Recurse -ErrorAction SilentlyContinue | Select-Object -ExpandProperty FullName
    foreach ($c in $candidates) { if ($c -and (Test-Path $c)) { return $c } }
    throw "keytool not found. Install a JDK with:  winget install Microsoft.OpenJDK.21  then run this script again."
}

function Assert-Gh([string]$What) {
    if ($LASTEXITCODE -ne 0) { throw "Could not $What." }
}

# --- checks: nothing is changed until all of these pass -----------------------------------
$keytool = Find-Keytool
if (-not (Get-Command gh -ErrorAction SilentlyContinue)) {
    throw "GitHub CLI not found. Install with:  winget install GitHub.cli  then run:  gh auth login"
}
if (-not (Test-Path $Jks)) {
    throw "No keystore at $Jks. Get the file from the Edge IT vault, or pass its path with -Jks."
}
foreach ($wf in 'edge-build.yml', 'edge-release.yml') {
    $text = gh api "repos/$Repo/contents/.github/workflows/$wf" -H 'Accept: application/vnd.github.raw' | Out-String
    Assert-Gh "read $wf from main"
    if ($text -notmatch "(?m)^\s*environment:.*\b$envName\b") {
        throw "$wf on main does not use the '$envName' environment yet. Merge that change first."
    }
}

$pw = Read-MaskedPassword 'Upload key password'
$env:EDGE_KS_PW = $pw
try {
    & $keytool -list -keystore $Jks -alias $Alias -storepass:env EDGE_KS_PW | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "That password or alias does not open $Jks. Nothing was changed." }
}
finally {
    Remove-Item Env:\EDGE_KS_PW -ErrorAction SilentlyContinue
}

# --- environment --------------------------------------------------------------------------
'{"deployment_branch_policy":{"protected_branches":false,"custom_branch_policies":true}}' |
    gh api -X PUT "repos/$Repo/environments/$envName" --input - | Out-Null
Assert-Gh "create the '$envName' environment"

$policies = "repos/$Repo/environments/$envName/deployment-branch-policies"
# No quotes inside the jq filter: Windows PowerShell 5.1 strips them from native arguments.
$have = @((gh api $policies | Out-String | ConvertFrom-Json).branch_policies |
    Where-Object { $_ } | ForEach-Object { "$($_.type):$($_.name)" })
Assert-Gh 'read the environment rules'
$want = 'branch:main', 'tag:v*'
$extra = @($have | Where-Object { $want -cnotcontains $_ })
if ($extra.Count -gt 0) {
    throw "The environment also allows: $($extra -join ', '). Remove that in Settings > Environments, then run this again."
}
foreach ($rule in $want) {
    if ($have -ccontains $rule) { continue }
    $type, $name = $rule -split ':', 2
    gh api -X POST $policies -f "name=$name" -f "type=$type" | Out-Null
    Assert-Gh "allow the $type $name"
}
Write-Host "Environment '$envName' allows only the branch main and tags v*."

# --- secrets ------------------------------------------------------------------------------
$secrets = [ordered]@{
    EDGE_UPLOAD_KEYSTORE_B64      = [Convert]::ToBase64String([IO.File]::ReadAllBytes($Jks))
    EDGE_UPLOAD_KEYSTORE_PASSWORD = $pw
    EDGE_UPLOAD_KEY_ALIAS         = $Alias
    EDGE_UPLOAD_KEY_PASSWORD      = $pw   # PKCS12 keystores use one password for store and key
}
foreach ($name in $secrets.Keys) {
    $secrets[$name] | gh secret set $name --repo $Repo --env $envName
    Assert-Gh "set secret $name"
}
$names = @($secrets.Keys)
$pw = $null; $secrets = $null
Write-Host 'The four signing secrets are in the environment.'

$repoWide = @(gh secret list --repo $Repo | ForEach-Object { ($_ -split '\s+')[0] } | Where-Object { $names -ccontains $_ })
Assert-Gh 'list the repository secrets'
if ($repoWide.Count -gt 0) {
    Write-Host "Still stored for the whole repository: $($repoWide -join ', ')"
    if ((Read-Host 'Remove those copies now? Type yes') -ceq 'yes') {
        foreach ($name in $repoWide) {
            gh secret delete $name --repo $Repo
            Assert-Gh "remove the repository secret $name"
        }
    }
    else {
        Write-Host 'Left in place. Other branches can still use them until they are removed.' -ForegroundColor Yellow
    }
}

gh workflow run edge-build.yml --repo $Repo --ref main
Assert-Gh 'start the Build workflow'
Write-Host 'Done. A Build of main is running; its APK should be named edge-it-vault-edge-signed.apk.' -ForegroundColor Green
