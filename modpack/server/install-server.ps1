# @PACK@ server: installs Forge @FORGE@ and downloads the pack's server mods from Modrinth (checked by SHA-1).
# Needs Java 17. Run install-server.bat (or this script) again after updating the pack: it only downloads what changed.
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
Set-Location -Path $PSScriptRoot
$forge = '@FORGE@'

if (-not (Get-Command java -ErrorAction SilentlyContinue)) {
    Write-Host 'Java 17 is needed: https://adoptium.net/temurin/releases/?version=17'
    exit 1
}
if (-not (Test-Path "libraries/net/minecraftforge/forge/$forge/win_args.txt")) {
    Write-Host "Installing Forge $forge..."
    Invoke-WebRequest -UseBasicParsing -Uri "https://maven.minecraftforge.net/net/minecraftforge/forge/$forge/forge-$forge-installer.jar" -OutFile forge-installer.jar
    if (Test-Path user_jvm_args.txt) { Copy-Item user_jvm_args.txt .jvm_args.keep }
    & java -jar forge-installer.jar --installServer | Out-File forge-install.log
    if ($LASTEXITCODE -ne 0) { Get-Content forge-install.log -Tail 30; exit 1 }
    if (Test-Path .jvm_args.keep) { Move-Item -Force .jvm_args.keep user_jvm_args.txt }
    Remove-Item forge-installer.jar
}

New-Item -ItemType Directory -Force -Path mods | Out-Null
$lines = Get-Content server-mods.tsv | Where-Object { $_ -ne '' }
$names = @{}
$n = 0
foreach ($line in $lines) {
    $n++
    $p = $line -split "`t"
    $file = Join-Path 'mods' $p[0]
    $names[$p[0]] = $true
    if ((Test-Path $file) -and ((Get-FileHash $file -Algorithm SHA1).Hash.ToLower() -eq $p[1])) { continue }
    Write-Host "[$n/$($lines.Count)] $($p[0])"
    Invoke-WebRequest -UseBasicParsing -Uri $p[2] -OutFile $file
    if ((Get-FileHash $file -Algorithm SHA1).Hash.ToLower() -ne $p[1]) {
        Remove-Item $file
        throw "Download of $($p[0]) is damaged, run the script again"
    }
}
$bundled = @{}
if (Test-Path bundled-mods.txt) { Get-Content bundled-mods.txt | ForEach-Object { if ($_.Trim()) { $bundled[$_.Trim()] = $true } } }
Get-ChildItem mods -Filter *.jar | Where-Object { -not $names.ContainsKey($_.Name) -and -not $bundled.ContainsKey($_.Name) -and -not $_.Name.StartsWith('tacztycoon-') -and -not $_.Name.StartsWith('dusklegion-') } | ForEach-Object {
    Write-Host "removing old $($_.Name)"
    Remove-Item $_.FullName
}

if (-not ((Test-Path eula.txt) -and (Select-String -Path eula.txt -Pattern 'eula=true' -Quiet))) {
    $answer = Read-Host 'Do you accept the Minecraft EULA (https://aka.ms/MinecraftEULA)? [y/N]'
    if ($answer -eq 'y' -or $answer -eq 'Y') { 'eula=true' | Out-File -Encoding ascii eula.txt } else { 'eula=false' | Out-File -Encoding ascii eula.txt }
}
Write-Host ''
Write-Host 'Ready: @MODS@ mods. Start the server with run.bat (memory: user_jvm_args.txt).'
