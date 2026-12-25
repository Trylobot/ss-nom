param(
    [string]$Game = 'C:\Program Files (x86)\Fractal Softworks\Starsector',
    [string]$Jdk = 'C:\Program Files\Java\jdk-17',
    [switch]$Test
)
$ErrorActionPreference = 'Stop'
$classpath = @(
    "$Game\starsector-core\*"
    "$Game\mods\LazyLib\jars\*"
    "$Game\mods\Console Commands\jars\*"
    "$Game\mods\GraphicsLib\jars\*"
    "$Game\mods\MagicLib\jars\*"
) -join ';'
$classes = Join-Path $PSScriptRoot "build\classes-$(New-Guid)"
New-Item -ItemType Directory -Path $classes | Out-Null
$sources = Get-ChildItem "$PSScriptRoot\src" -Recurse -Filter *.java
& "$Jdk\bin\javac.exe" --release 17 -encoding UTF-8 -proc:none -sourcepath "$PSScriptRoot\src" -classpath $classpath -d $classes $sources.FullName
if ($LASTEXITCODE) { throw 'Compilation failed' }
if ($Test) {
    & "$PSScriptRoot\tests\ContentTest.ps1" -Game $Game
    & "$Jdk\bin\javac.exe" --release 17 -proc:none -sourcepath "$PSScriptRoot\tests" -classpath "$classes;$classpath" -d "$classes\tests" "$PSScriptRoot\tests\ColonyTest.java" "$PSScriptRoot\tests\MagicCombatTest.java"
    if ($LASTEXITCODE) { throw 'Test compilation failed' }
    # Exercise the campaign without the optional MagicLib runtime.
    $runtime = $classpath.Replace(";$Game\mods\MagicLib\jars\*", '')
    & "$Jdk\bin\java.exe" -ea -classpath "$classes\tests;$classes;$runtime" data.scripts.world.systems.ColonyTest
    if ($LASTEXITCODE) { throw 'Colony tests failed' }
    & "$Jdk\bin\java.exe" -ea -classpath "$classes\tests;$classes;$classpath;$Game\mods\LazyLib\jars\internal\*" data.scripts.MagicCombatTest
    if ($LASTEXITCODE) { throw 'MagicLib tests failed' }
}
& "$Jdk\bin\jar.exe" --create --file "$PSScriptRoot\jars\TheNomads.jar" -C $classes data
if ($LASTEXITCODE) { throw 'Packaging failed' }
