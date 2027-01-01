param(
    [string]$StarsectorPath = 'E:\SSD Games\Starsector'
)
$ErrorActionPreference = 'Stop'
$core = Join-Path $StarsectorPath 'starsector-core'
$required = @('starfarer.api.jar', 'starfarer_obf.jar', 'fs.common_obf.jar', 'log4j-1.2.9.jar', 'lwjgl.jar')
$classpath = ($required | ForEach-Object { $path = Join-Path $core $_; if (-not (Test-Path -LiteralPath $path)) { throw "Missing game library: $path" }; $path }) -join ';'
$build = Join-Path $PSScriptRoot 'build'
New-Item -ItemType Directory -Force -Path $build, (Join-Path $PSScriptRoot 'jars') | Out-Null
$sources = Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'src') -Recurse -Filter '*.java' -File | ForEach-Object { $_.FullName }
& javac --release 8 -encoding UTF-8 -classpath $classpath -d $build $sources
if ($LASTEXITCODE -ne 0) { throw 'Compilation failed.' }
& jar cf (Join-Path $PSScriptRoot 'jars\StarsectorFilterMod.jar') -C $build starsector
if ($LASTEXITCODE -ne 0) { throw 'JAR creation failed.' }
Write-Host 'Built jars/StarsectorFilterMod.jar'
