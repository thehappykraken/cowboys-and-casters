param(
    [Parameter(Mandatory=$true)][string]$ServerRoot,
    [string]$WorldName = "world"
)

$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $PSScriptRoot
$Jar = Get-ChildItem "$ProjectRoot\build\libs\forager-paper-*.jar" | Sort-Object LastWriteTime -Descending | Select-Object -First 1
$DataPack = Get-ChildItem "$ProjectRoot\build\distributions\forager-datapack-*.zip" | Sort-Object LastWriteTime -Descending | Select-Object -First 1
if (-not $Jar -or -not $DataPack) { throw "Build artifacts are missing. Run .\gradlew.bat build first." }
if (-not (Test-Path $ServerRoot -PathType Container)) { throw "Server root does not exist: $ServerRoot" }

$Plugins = Join-Path $ServerRoot "plugins"
$DataPacks = Join-Path (Join-Path $ServerRoot $WorldName) "datapacks"
New-Item -ItemType Directory -Force -Path $Plugins, $DataPacks | Out-Null
$Existing = @(
    Get-ChildItem "$Plugins\forager-paper-*.jar" -ErrorAction SilentlyContinue
    Get-ChildItem "$DataPacks\forager-datapack-*.zip" -ErrorAction SilentlyContinue
)
if ($Existing.Count -gt 0) {
    $Backup = Join-Path $ServerRoot ("backups\forager-plugin-" + (Get-Date -Format "yyyyMMdd-HHmmss"))
    New-Item -ItemType Directory -Force -Path $Backup | Out-Null
    $Existing | Copy-Item -Destination $Backup
    $Existing | Remove-Item
}
Copy-Item $Jar.FullName -Destination $Plugins
Copy-Item $DataPack.FullName -Destination $DataPacks -Force
Write-Host "Installed $($Jar.Name) and $($DataPack.Name). Host the resource pack separately, configure its URL/SHA-1, then restart Paper."
