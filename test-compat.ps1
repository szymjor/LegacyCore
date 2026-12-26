param([string]$JavaHome=$env:JAVA_HOME,[string]$ClientLibraries)
$ErrorActionPreference='Stop'
$cacheRoot=& (Join-Path $PSScriptRoot 'cache-root.ps1')
Set-Location $PSScriptRoot
if(!$JavaHome){$JavaHome=(Get-ChildItem "$cacheRoot\tools\jdk" -Directory|Select-Object -First 1).FullName}
if(!$ClientLibraries){$ClientLibraries=Join-Path $cacheRoot 'runtime\libraries'}
$javac=Join-Path $JavaHome 'bin\javac.exe';$java=Join-Path $JavaHome 'bin\java.exe'
$modern=@(Get-ChildItem "$cacheRoot\tools\lwjgl3" -Filter *.jar|Where-Object Name -notmatch 'natives'|ForEach-Object FullName)+@((Join-Path $PSScriptRoot 'dist\legacycore-lwjgl3-compat.jar'))
$cp=(@((Join-Path $PSScriptRoot 'dist\legacycore-loader-0.5.0.jar'))+$modern)-join [IO.Path]::PathSeparator
$out=Join-Path $PSScriptRoot 'build\compat-tests';New-Item -ItemType Directory -Force $out|Out-Null
& $javac --release 25 -cp $cp -d $out 'compat\tests\Audit.java' 'compat\tests\InputProbe.java' 'compat\tests\DisplayLifecycleProbe.java'
if($LASTEXITCODE){throw 'Compatibility test compilation failed'}
$legacy=@(Get-ChildItem $ClientLibraries -Recurse -Filter *.jar|Where-Object Name -match 'minecraft-1.8.9-client|librarylwjglopenal|soundsystem|twitch-6.5|realms-1.7.59'|ForEach-Object FullName)
if(!($legacy|Where-Object {$_ -match 'minecraft-1.8.9-client'})){throw 'Minecraft client JAR required'}
& $java -cp "$out;$cp" Audit @modern -- @legacy
if($LASTEXITCODE){throw 'Unresolved compatibility API'}
& $java -cp "$out;$cp" InputProbe
if($LASTEXITCODE){throw 'Input adapter test failed'}

$natives=@(Get-ChildItem "$cacheRoot\tools\lwjgl3" -Filter '*natives-windows.jar'|ForEach-Object FullName)-join [IO.Path]::PathSeparator
& $java --enable-native-access=ALL-UNNAMED -cp "$out;$cp;$natives" DisplayLifecycleProbe
if($LASTEXITCODE){throw 'Compatibility window/audio lifecycle test failed'}

& "$PSScriptRoot/test-projection.ps1" -JavaHome $JavaHome -ClientLibraries $ClientLibraries

