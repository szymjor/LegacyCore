param(
    [string]$JavaHome=$env:JAVA_HOME,
    [string]$Java8Home,
    [switch]$UseEcj,
    [string]$PrismLibraries
)
$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
Add-Type -AssemblyName System.IO.Compression.FileSystem
$java=if($JavaHome){Join-Path $JavaHome 'bin\java.exe'}else{'java'}
$javac=if($JavaHome){Join-Path $JavaHome 'bin\javac.exe'}else{'javac'}
$java8=if($Java8Home){Join-Path $Java8Home 'bin\java.exe'}else{$env:LEGACYCORE_TEST_JAVA8}
function Check { if($LASTEXITCODE -ne 0){throw "Java tool exited $LASTEXITCODE"} }
$build=Join-Path $PSScriptRoot ('build\run-'+[Guid]::NewGuid().ToString('N'))
$classes=Join-Path $build 'classes'
$ex=Join-Path $build 'example'
$metrics=Join-Path $build 'metrics'
$fixture=Join-Path $build 'fixture'
$mods=Join-Path $build 'test-game\legacycore-mods'
$testclasses=Join-Path $build 'testclasses'
$stage=Join-Path $build 'stage'
$dist=Join-Path $PSScriptRoot 'dist'
$tools=Join-Path $PSScriptRoot 'tools'
foreach($p in @($classes,$ex,$metrics,$fixture,$mods,$testclasses,$stage,$dist,$tools)){New-Item -ItemType Directory -Force $p | Out-Null}
function Get-Dependency([string]$name,[string]$url,[string]$sha) {
    $file=Join-Path $tools $name
    if(!(Test-Path -LiteralPath $file)){Invoke-WebRequest -UseBasicParsing -Uri $url -OutFile $file}
    if((Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash -ne $sha){throw "Dependency checksum mismatch: $name"}
    return $file
}
$asm=Get-Dependency 'asm-9.7.1.jar' 'https://repo.maven.apache.org/maven2/org/ow2/asm/asm/9.7.1/asm-9.7.1.jar' '8CADD43AC5EB6D09DE05FAECCA38B917A040BB9139C7EDEB4CC81C740B713281'
if($UseEcj) {
    if(!$Java8Home){throw '-UseEcj requires -Java8Home (Java 8 runtime for the boot classpath).'}
    $ecj=Get-Dependency 'ecj-3.38.0.jar' 'https://repo.maven.apache.org/maven2/org/eclipse/jdt/ecj/3.38.0/ecj-3.38.0.jar' '97C566B120009C203A2FC8B291F4A9ADBC171CF1CCB70F06F6B4E1828C00CE8E'
    $rt=Join-Path $Java8Home 'lib\rt.jar'
    if(!(Test-Path -LiteralPath $rt)){ $rt=Join-Path $Java8Home 'jre\lib\rt.jar' }
    if(!(Test-Path -LiteralPath $rt)){throw 'Java 8 rt.jar not found'}
}
function Compile([string]$output,[string]$cp,[string[]]$sources) {
    $options=@('-encoding','UTF-8','-proc:none','-d',$output)
    if($cp){$options+=@('-cp',$cp)}
    if($UseEcj){ & $java -jar $ecj -source 8 -target 8 -bootclasspath $rt @options @sources }
    else { & $javac --release 8 @options @sources }
    Check
}
function Sources([string]$path) { @(Get-ChildItem -LiteralPath $path -Recurse -Filter *.java | ForEach-Object FullName) }
function New-Jar([string]$target,[string]$directory) {
    if(Test-Path -LiteralPath $target){Remove-Item -LiteralPath $target}
    $archive=[IO.Compression.ZipFile]::Open($target,[IO.Compression.ZipArchiveMode]::Create)
    try {
        $manifest=Join-Path $directory 'META-INF\MANIFEST.MF'
        if(Test-Path -LiteralPath $manifest){[IO.Compression.ZipFileExtensions]::CreateEntryFromFile($archive,$manifest,'META-INF/MANIFEST.MF') | Out-Null}
        foreach($file in Get-ChildItem -LiteralPath $directory -Recurse -File | Sort-Object FullName) {
            $name=$file.FullName.Substring($directory.Length+1).Replace('\','/')
            if($name -eq 'META-INF/MANIFEST.MF'){continue}
            [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($archive,$file.FullName,$name) | Out-Null
        }
    } finally {$archive.Dispose()}
}
$loader=Join-Path $dist 'legacycore-loader-0.3.0.jar'
Compile $classes $asm (Sources 'src\main\java')
$depDir=Join-Path $stage 'asm'
[IO.Compression.ZipFile]::ExtractToDirectory($asm,$depDir)
Copy-Item -LiteralPath (Join-Path $depDir 'org') -Destination $classes -Recurse
New-Item -ItemType Directory -Force (Join-Path $classes 'META-INF\licenses') | Out-Null
Copy-Item -LiteralPath 'third-party\ASM-LICENSE.txt' -Destination (Join-Path $classes 'META-INF\licenses\ASM-LICENSE.txt')
$manifest=Join-Path $classes 'META-INF\MANIFEST.MF'
[IO.File]::WriteAllText($manifest,("Manifest-Version: 1.0"+[char]13+[char]10+"Main-Class: dev.legacycore.bootstrap.Bootstrap"+[char]13+[char]10+"Premain-Class: dev.legacycore.bootstrap.ModrinthAgent"+[char]13+[char]10+[char]13+[char]10),[Text.UTF8Encoding]::new($false))
New-Jar $loader $classes
Compile $ex $loader (Sources 'example\src')
Copy-Item -LiteralPath 'example\legacycore.properties' -Destination $ex
New-Jar (Join-Path $dist 'hello-mod.jar') $ex
Compile $metrics $loader (Sources 'metrics\src')
Copy-Item -LiteralPath 'metrics\legacycore.properties' -Destination $metrics
New-Jar (Join-Path $dist 'frame-metrics.jar') $metrics
Compile $fixture '' (Sources 'tests\src\net')
Compile $testclasses "$loader;$fixture" (@(Sources 'tests\src\testmods')+@(Sources 'tests\src\dev'))
function Make-Mod([string]$name,[string]$id,[string]$dep,[string]$clazz) {
    $dir=Join-Path $stage ([Guid]::NewGuid().ToString('N'))
    New-Item -ItemType Directory -Force (Join-Path $dir 'testmods') | Out-Null
    [IO.File]::WriteAllLines((Join-Path $dir 'legacycore.properties'),@("id=$id","version=1","api=2","entrypoint=testmods.$clazz","depends=$dep"))
    Copy-Item -LiteralPath (Join-Path $testclasses "testmods\$clazz.class") -Destination (Join-Path $dir 'testmods')
    New-Jar (Join-Path $mods $name) $dir
}
Make-Mod 'z-first.jar' 'first' '' 'First'
Make-Mod 'a-second.jar' 'second' 'first' 'Second'
$cp="$loader;$fixture"
$game=Split-Path $mods
& $java '-Dlegacycore.gameMain=net.minecraft.test.Fixture' -cp $cp dev.legacycore.bootstrap.Bootstrap --gameDir $game sentinel; Check
& $java "-javaagent:$loader=$game" -cp $fixture net.minecraft.test.Fixture --gameDir $game sentinel; Check
& $java -cp "$loader;$testclasses" dev.legacycore.bootstrap.RenderModuleUnitTest; Check
if($java8) {
    & $java8 "-javaagent:$loader=$game" -Xverify:all -cp $fixture net.minecraft.test.Fixture --gameDir $game sentinel; Check
    Write-Host "PASS: Java 8 agent compatibility"
}
$metricsGame=Join-Path $build 'metrics-game'
New-Item -ItemType Directory -Force (Join-Path $metricsGame 'legacycore-mods') | Out-Null
Copy-Item -LiteralPath (Join-Path $dist 'frame-metrics.jar') -Destination (Join-Path $metricsGame 'legacycore-mods')
Copy-Item -LiteralPath (Join-Path $dist 'hello-mod.jar') -Destination (Join-Path $metricsGame 'legacycore-mods')
$metricJava=if($java8){$java8}else{$java}
$previousPreference=$ErrorActionPreference; $ErrorActionPreference='Continue'
try { $metricOutput=& $metricJava "-javaagent:$loader=$metricsGame" -cp "$fixture;$testclasses" dev.legacycore.test.MetricsFixture 2>&1; $metricCode=$LASTEXITCODE }
finally { $ErrorActionPreference=$previousPreference }
$metricText=$metricOutput | Out-String
Write-Host $metricText
if($metricCode -ne 0 -or $metricText -notmatch 'Frame window: 240 intervals.*p95.*p99.*ticks 241' -or $metricText -notmatch 'PASS: complete synthetic metrics window' -or $metricText -notmatch 'Hello from an independent mod!'){throw 'Metrics window or API v1 example did not publish expected output'}
if($PrismLibraries) {
    if(!$java8){throw '-PrismLibraries requires a Java 8 runtime'}
    $gameJar=Join-Path $PrismLibraries 'com\mojang\minecraft\1.8.9\minecraft-1.8.9-client.jar'
    if(!(Test-Path -LiteralPath $gameJar)){throw 'Cached Minecraft 1.8.9 client JAR not found'}
    $probeGame=Join-Path $build 'probe-game'
    New-Item -ItemType Directory -Force (Join-Path $probeGame 'legacycore-mods') | Out-Null
    Copy-Item -LiteralPath (Join-Path $dist 'frame-metrics.jar') -Destination (Join-Path $probeGame 'legacycore-mods')
    $libs=@(Get-ChildItem -LiteralPath $PrismLibraries -Recurse -File -Filter *.jar | Where-Object { $_.FullName -notmatch '[\\/]com[\\/]mojang[\\/]minecraft[\\/]' } | ForEach-Object FullName)
    $probeCp=(@($testclasses,$gameJar)+$libs) -join [IO.Path]::PathSeparator
    & $java8 "-javaagent:$loader=$probeGame" -Xverify:all -cp $probeCp dev.legacycore.test.ClientClassProbe; Check
    & $java8 "-javaagent:$loader=$probeGame" '-Dlegacycore.skipWorldTransitionGc=true' -Xverify:all -cp "$loader;$probeCp" dev.legacycore.test.WorldGcProbe; Check
    & $java8 "-javaagent:$loader=$probeGame" '-Dlegacycore.clientOptimizations=true' '-Dlegacycore.profileChunks=true' -Xverify:all -cp "$loader;$probeCp" dev.legacycore.test.RenderProbe; Check
    $before = & $java8 -Xverify:all -cp "$loader;$probeCp" dev.legacycore.test.VisibilityProbe; Check
    $after = & $java8 "-javaagent:$loader=$probeGame" '-Dlegacycore.clientOptimizations=true' -Xverify:all -cp "$loader;$probeCp" dev.legacycore.test.VisibilityProbe; Check
    $before | Write-Host
    $after | Write-Host
    $expectedDigest = $before | Where-Object { $_ -match '^VISIBILITY DIGEST: ' }
    $actualDigest = $after | Where-Object { $_ -match '^VISIBILITY DIGEST: ' }
    if (!$expectedDigest -or $expectedDigest -ne $actualDigest) { throw 'Visibility parity failure' }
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
Write-Host "Build and tests passed. Distribution: $dist"

