param([string]$JavaHome=$env:JAVA_HOME)
$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
$jc=if($JavaHome){Join-Path $JavaHome 'bin\javac.exe'}else{'javac'}
$jar=if($JavaHome){Join-Path $JavaHome 'bin\jar.exe'}else{'jar'}
$java=if($JavaHome){Join-Path $JavaHome 'bin\java.exe'}else{'java'}
function Check { if($LASTEXITCODE -ne 0){throw "Java tool exited $LASTEXITCODE"} }
$build=Join-Path $PSScriptRoot ('build\run-'+[Guid]::NewGuid().ToString('N'))
$classes=Join-Path $build 'classes'
$ex=Join-Path $build 'example'
$fixture=Join-Path $build 'fixture'
$mods=Join-Path $build 'test-game\legacycore-mods'
$testclasses=Join-Path $build 'testclasses'
$stage=Join-Path $build 'stage'
$dist=Join-Path $PSScriptRoot 'dist'
foreach($p in @($classes,$ex,$fixture,$mods,$testclasses,$stage,$dist)){New-Item -ItemType Directory -Force $p | Out-Null}
$loader=Join-Path $dist 'legacycore-loader-0.1.1.jar'
& $jc --release 8 -encoding UTF-8 -d $classes @(Get-ChildItem src\main\java -Recurse -Filter *.java | ForEach-Object FullName); Check
$manifest=Join-Path $stage 'MANIFEST.MF'
[IO.File]::WriteAllLines($manifest,@('Manifest-Version: 1.0','Main-Class: dev.legacycore.bootstrap.Bootstrap','Premain-Class: dev.legacycore.bootstrap.ModrinthAgent',''))
& $jar cfm $loader $manifest -C $classes .; Check
& $jc --release 8 -encoding UTF-8 -cp $loader -d $ex @(Get-ChildItem example\src -Recurse -Filter *.java | ForEach-Object FullName); Check
& $jar cf (Join-Path $dist 'hello-mod.jar') -C $ex . -C (Join-Path $PSScriptRoot 'example') legacycore.properties; Check
& $jc --release 8 -d $fixture tests\src\net\minecraft\test\Fixture.java; Check
& $jc --release 8 -cp $loader -d $testclasses @(Get-ChildItem tests\src\testmods -Filter *.java | ForEach-Object FullName); Check
function Make-Mod([string]$name,[string]$id,[string]$dep,[string]$clazz) {
  $meta=Join-Path $stage 'legacycore.properties'
  [IO.File]::WriteAllLines($meta,@("id=$id","version=1","api=1","entrypoint=testmods.$clazz","depends=$dep"))
  & $jar cf (Join-Path $mods $name) -C $testclasses "testmods/$clazz.class" -C $stage legacycore.properties; Check
}
Make-Mod 'z-first.jar' 'first' '' 'First'
Make-Mod 'a-second.jar' 'second' 'first' 'Second'
$cp="$loader;$fixture"
$game=Split-Path $mods
& $java '-Dlegacycore.gameMain=net.minecraft.test.Fixture' -cp $cp dev.legacycore.bootstrap.Bootstrap --gameDir $game sentinel; Check
& $java "-javaagent:$loader=$game" -cp $fixture net.minecraft.test.Fixture --gameDir $game sentinel; Check
$java8=$env:LEGACYCORE_TEST_JAVA8
if($java8) {
  & $java8 "-javaagent:$loader=$game" -cp $fixture net.minecraft.test.Fixture --gameDir $game sentinel; Check
  Write-Host "PASS: Java 8 agent compatibility"
}
function Expect-Failure([string]$pattern) {
  $prev=$ErrorActionPreference; $ErrorActionPreference='Continue'
  try { $out=& $java '-Dlegacycore.gameMain=net.minecraft.test.Fixture' -cp $cp dev.legacycore.bootstrap.Bootstrap --gameDir $game sentinel 2>&1; $code=$LASTEXITCODE }
  finally { $ErrorActionPreference=$prev }
  if($code -eq 0 -or (($out | Out-String) -notmatch $pattern)){throw "Expected failure: $pattern"}
  Write-Host "PASS: correctly rejected $pattern"
}
Move-Item -LiteralPath (Join-Path $mods 'z-first.jar') -Destination (Join-Path $stage 'first.jar')
Expect-Failure 'Missing dependency: first'
Make-Mod 'z-cycle.jar' 'first' 'second' 'First'
Expect-Failure 'Dependency cycle'
Make-Mod 'dup.jar' 'second' '' 'Second'
Expect-Failure 'Duplicate mod id'
Write-Host "Build and 5 test scenarios passed. Distribution: $dist"
