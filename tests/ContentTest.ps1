param([string]$Game)
$ErrorActionPreference = 'Stop'
& "$PSScriptRoot\WeaponSpecs.ps1"
$info = Get-Content -Raw "$PSScriptRoot\..\mod_info.json" | ConvertFrom-Json
$version = (Get-Content -Raw "$PSScriptRoot\..\nomads.version" | ConvertFrom-Json).modVersion
if ($info.version -cne "$($version.major).$($version.minor).$($version.patch)") {
    throw 'Version checker and mod_info.json disagree'
}
$achievements = Import-Csv "$PSScriptRoot\..\data\config\magic_achievements.csv"
$hooks = Get-ChildItem "$PSScriptRoot\..\src" -Recurse -Filter *.java |
    Select-String '\bunlock\("(nom_[^"]+)"\)' |
    ForEach-Object { $_.Matches[0].Groups[1].Value }
if ($achievements.Count -ne 7 -or (Compare-Object $achievements.id $hooks -CaseSensitive)) {
    throw 'MagicLib achievements do not match their campaign triggers'
}
Write-Output 'Validated seven MagicLib achievement triggers'
$data = Join-Path $PSScriptRoot '..\data'
$core = Join-Path $Game 'starsector-core\data'
function Read-ModJson($file) {
    ((Get-Content -Raw -LiteralPath $file) -replace '(?m)#.*$', '' -replace ',\s*([}\]])', '$1') | ConvertFrom-Json
}
function Assert-KnownId($id, $ids, $source) {
    if ($id -and $id -cnotin $ids) { throw "Unknown ID $id in $source" }
}
$hulls = (Import-Csv "$data\hulls\ship_data.csv").id
$hulls += Get-ChildItem "$data\hulls\skins" -Filter *.skin | ForEach-Object { (Read-ModJson $_.FullName).skinHullId }
$weapons = (Import-Csv "$data\weapons\weapon_data.csv").id + (Import-Csv "$core\weapons\weapon_data.csv").id
$mods = (Import-Csv "$data\hullmods\hull_mods.csv").id + (Import-Csv "$core\hullmods\hull_mods.csv").id
$wings = Import-Csv "$data\hulls\wing_data.csv" -WarningAction SilentlyContinue
$variants = foreach ($file in Get-ChildItem "$data\variants" -Recurse -Filter *.variant) {
    $v = Read-ModJson $file.FullName
    Assert-KnownId $v.hullId $hulls $file.Name
    foreach ($mod in ($v.hullMods + $v.permaMods)) { Assert-KnownId $mod $mods $file.Name }
    foreach ($group in $v.weaponGroups) {
        foreach ($weapon in $group.weapons.PSObject.Properties.Value) { Assert-KnownId $weapon $weapons $file.Name }
    }
    $v.variantId
}
foreach ($wing in $wings) { Assert-KnownId $wing.variant $variants $wing.id }
$missions = Import-Csv "$data\missions\mission_list.csv"
foreach ($row in $missions) {
    $name = $row.mission
    $source = Get-Content -Raw "$PSScriptRoot\..\src\data\missions\$name\MissionDefinition.java"
    foreach ($match in [regex]::Matches($source, '"(nom_\w+)"')) {
        Assert-KnownId $match.Groups[1].Value ($variants + $wings.id) $name
    }
    foreach ($file in 'descriptor.json','mission_text.txt') {
        if (!(Test-Path "$data\missions\$name\$file")) { throw "Missing $name/$file" }
    }
}
$offer = Import-Csv "$data\campaign\rules.csv" | Where-Object id -eq grantAbilityOasisDeepDreamOption
if ($offer.conditions -notmatch '\$player.credits >= 10000' -or $offer.script -notmatch 'RemoveCommodity credits 10000' -or
    $offer.script -notmatch 'AddAbility oasis_scan' -or $offer.script -notmatch 'AddRemoveCommodity oasis_locator 1 true') {
    throw 'Invalid Hallucinomagnetic Locator purchase'
}
Write-Output "Validated $($missions.Count) missions and Locator purchase rule"
$types = @{ SHIP = $variants; HULLMOD_SPEC = $mods; FIGHTER_LPC = $wings.id }
$nur = Get-Content -Raw "$PSScriptRoot\..\src\data\scripts\world\systems\TheNomadsNur.java"
$items = [regex]::Matches($nur, 'new StockDescriptor\(StockDescriptor\.(\w+), "([^"]+)"')
if (!$items.Count) { throw 'No stock descriptors found' }
foreach ($item in $items) {
    Assert-KnownId $item.Groups[2].Value $types[$item.Groups[1].Value] 'station inventory'
}
Write-Output "Validated $($variants.Count) variants, $($wings.Count) wings and $($items.Count) inventory entries"

$logic = Get-Content -Raw "$PSScriptRoot\..\src\data\scripts\NomadAchievements.java"
$jobs = (Get-Content -Raw "$data\config\modFiles\magicBounty_data.json" | ConvertFrom-Json).PSObject.Properties
$paints = Import-Csv "$data\config\paintjobs\magic_paintjobs.csv"
$trails = Import-Csv "$data\config\modFiles\magicTrail_data.csv"
if (@($jobs).Count -ne 3 -or $paints.Count -ne 3 -or $trails.Count -ne 4) { throw 'Missing MagicLib content' }
foreach ($entry in $jobs) {
    $job = $entry.Value
    if ($job.job_memKey -cne ('$' + $entry.Name) -or !$logic.Contains($job.job_memKey + '_succeeded')) {
        throw "Missing completion trigger for $($entry.Name)"
    }
    Assert-KnownId $job.fleet_flagship_variant $variants $entry.Name
    foreach ($ship in $job.fleet_preset_ships) { Assert-KnownId $ship[0] $variants $entry.Name }
}
function Get-PngSize($path) {
    [BitConverter]::ToString([IO.File]::ReadAllBytes($path), 16, 8)
}
foreach ($paint in $paints) {
    Assert-KnownId $paint.hullIds $hulls $paint.id
    $base = Read-ModJson "$data\hulls\$($paint.hullIds).ship"
    if (!$logic.Contains($paint.id) -or (Get-PngSize "$data\..\$($paint.spriteId)") -ne (Get-PngSize "$data\..\$($base.spriteName)")) {
        throw "Invalid paintjob $($paint.id)"
    }
}
$projectiles = Get-ChildItem "$data\weapons" -Recurse -Filter *.proj | Select-String '^\s*"id"\s*:\s*"([^"]+)"' |
    ForEach-Object { $_.Matches[0].Groups[1].Value }
$settings = Get-Content -Raw "$Game\mods\MagicLib\data\config\settings.json"
foreach ($trail in $trails) {
    Assert-KnownId $trail.projectile $projectiles $trail.trail
    if (!$settings.Contains($trail.sprite)) { throw "Missing trail sprite $($trail.sprite)" }
}
Write-Output 'Validated Nomad contract fleets, paintjobs and projectile trails'
