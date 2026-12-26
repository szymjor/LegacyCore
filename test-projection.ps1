param([string]$JavaHome=$env:JAVA_HOME,[string]$ClientLibraries)
$ErrorActionPreference='Stop'
$cacheRoot=& (Join-Path $PSScriptRoot 'cache-root.ps1')
$root=$PSScriptRoot
if(!$JavaHome){$JavaHome=(Get-ChildItem "$cacheRoot/tools/jdk" -Directory|Select-Object -First 1).FullName}
if(!$ClientLibraries){$ClientLibraries=Join-Path $cacheRoot 'runtime/libraries'}
$out=(New-Item -ItemType Directory -Force (Join-Path $root ('build/projection-'+[Guid]::NewGuid().ToString('N')))).FullName
$legacy=@(Get-Content "$root/docs/CLIENT-LIBRARIES.txt"|Where-Object {$_ -match '^org/lwjgl/' -and $_ -notmatch 'natives-windows'}|ForEach-Object {Join-Path $ClientLibraries $_})
$modern=@((Join-Path $root 'dist/legacycore-lwjgl3-compat.jar'))+@(Get-ChildItem "$cacheRoot/tools/lwjgl3" -Filter *.jar|ForEach-Object FullName)
$java=Join-Path $JavaHome 'bin/java.exe'
& (Join-Path $JavaHome 'bin/javac.exe') --release 25 -cp ($legacy -join ';') -d $out "$root/compat/tests/ProjectionProbe.java"
if($LASTEXITCODE){throw 'Projection probe compilation failed'}
& $java --enable-native-access=ALL-UNNAMED --add-opens=java.base/java.nio=ALL-UNNAMED "-Djava.library.path=$cacheRoot/runtime/natives" -cp ((@($out)+$legacy)-join ';') ProjectionProbe 2>&1 | Tee-Object "$out/legacy.log"
if($LASTEXITCODE){throw 'Legacy reference failed'}
& $java --enable-native-access=ALL-UNNAMED -cp ((@($out)+$modern)-join ';') ProjectionProbe 2>&1 | Tee-Object "$out/modern.log"
if($LASTEXITCODE){throw 'Modern projection failed'}
$ref=@(Get-Content "$out/legacy.log"|Where-Object {$_ -match '^PROJECTION '})
$now=@(Get-Content "$out/modern.log"|Where-Object {$_ -match '^PROJECTION '})
if($ref.Count-ne 9 -or $now.Count-ne 9 -or (Compare-Object $ref $now) -or ($now|Where-Object {$_ -notmatch ' error=0 '})){throw "Projection parity failed: $out"}
Write-Host "PASS: all nine projection matrices and GL errors match LWJGL 2 bit-for-bit. Logs: $out"
