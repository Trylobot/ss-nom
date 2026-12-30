[CmdletBinding()]
param([string]$OutputDirectory = $PSScriptRoot)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$root = Split-Path $PSScriptRoot -Parent
& "$root\tests\WeaponSpecs.ps1"
$version = (Get-Content -Raw "$root\mod_info.json" | ConvertFrom-Json).version
$path = Join-Path $OutputDirectory "ss-nom-$version.zip"
$files = @('mod_info.json', 'nomads.version', 'jars\TheNomads.jar', 'README.md', 'RELEASE_NOTES.md', 'NOTICE.md', 'LICENSE')
foreach ($dir in 'data','graphics','sounds','src') {
    $entries = Get-ChildItem "$root\$dir" -Recurse -File |
        Where-Object { $_.Extension -ne '.class' } |
        ForEach-Object { $_.FullName.Substring($root.Length + 1) }
    if (!$entries) { throw "Empty release directory $dir" }
    $files += $entries
}
foreach ($required in 'data\world\factions\factions.csv','data\world\factions\nomads.faction','jars\TheNomads.jar') {
    if (!(Test-Path -LiteralPath "$root\$required" -PathType Leaf)) { throw "Missing $required" }
}
# Create mode refuses to overwrite an existing release.
$zip = [IO.Compression.ZipFile]::Open($path, [IO.Compression.ZipArchiveMode]::Create)
try {
    foreach ($file in $files) {
        $entry = 'ss-nom/' + $file.Replace('\','/')
        [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, "$root\$file", $entry) | Out-Null
    }
} finally {
    $zip.Dispose()
}
Write-Output $path
