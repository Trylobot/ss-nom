param([string]$Weapons = "$PSScriptRoot\..\data\weapons")
$ErrorActionPreference = 'Stop'
$ids = @(Import-Csv -LiteralPath "$Weapons\weapon_data.csv" |
    Where-Object { $_.id -like 'nom_*' } | ForEach-Object { $_.id })
if (!$ids.Count) { throw 'No Nomad weapons found' }
foreach ($id in $ids) {
    $spec = Join-Path $Weapons "$id.wpn"
    if (!(Test-Path -LiteralPath $spec -PathType Leaf)) { throw "Missing weapon spec $id.wpn" }
    $content = (Get-Content -LiteralPath $spec -Raw) -replace '(?m)#.*$', ''
    if ([regex]::Match($content, '"id"\s*:\s*"([^"]+)"').Groups[1].Value -cne $id) {
        throw "Weapon ID mismatch in $spec"
    }
}
Write-Output "Validated $($ids.Count) Nomad weapon specs"
