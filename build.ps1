param(
    [string]$JavaHome=$env:JAVA_HOME,
    [string]$PrismLibraries,
    [string]$DistDirectory
)
$ErrorActionPreference='Stop'
$cacheRoot=& (Join-Path $PSScriptRoot 'cache-root.ps1')
Set-Location $PSScriptRoot
if (!$JavaHome) {
    $localJdk = @(Get-ChildItem (Join-Path $cacheRoot 'tools\jdk') -Directory -ErrorAction SilentlyContinue | Where-Object { Test-Path (Join-Path $_.FullName 'bin\javac.exe') })
    if ($localJdk.Count -eq 1) { $JavaHome = $localJdk[0].FullName }
}
Add-Type -AssemblyName System.IO.Compression.FileSystem
$java=if($JavaHome){Join-Path $JavaHome 'bin\java.exe'}else{'java'}
$javac=if($JavaHome){Join-Path $JavaHome 'bin\javac.exe'}else{'javac'}
function Check { if($LASTEXITCODE -ne 0){throw "Java tool exited $LASTEXITCODE"} }
$version = & $javac -version 2>&1 | Out-String
Check
if ($version -notmatch 'javac (25)(\.|\s|$)') { throw "JDK 25 is required; found $version" }
Write-Host $version.Trim()
$build=Join-Path $PSScriptRoot ('build\run-'+[Guid]::NewGuid().ToString('N'))
$classes=Join-Path $build 'classes'
$ex=Join-Path $build 'example'
$metrics=Join-Path $build 'metrics'
$fixture=Join-Path $build 'fixture'
$mods=Join-Path $build 'test-game\legacycore-mods'
$testclasses=Join-Path $build 'testclasses'
$stage=Join-Path $build 'stage'
$dist=if($DistDirectory){[IO.Path]::GetFullPath($DistDirectory)}else{Join-Path $PSScriptRoot 'dist'}
$tools=Join-Path $cacheRoot 'tools'
foreach($p in @($classes,$ex,$metrics,$fixture,$mods,$testclasses,$stage,$dist,$tools)){New-Item -ItemType Directory -Force $p | Out-Null}
function Get-Dependency([string]$name,[string]$url,[string]$sha) {
    $file=Join-Path $tools $name
    if(!(Test-Path -LiteralPath $file)){Invoke-WebRequest -UseBasicParsing -Uri $url -OutFile $file}
    if((Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash -ne $sha){throw "Dependency checksum mismatch: $name"}
    return $file
}
$asm=Get-Dependency 'asm-9.11.1.jar' 'https://repo.maven.apache.org/maven2/org/ow2/asm/asm/9.11.1/asm-9.11.1.jar' 'AE4E6E10D59D0A1500317764B21881AD883F8550E33C66E6142F7032C6FB566C'
function Compile([string]$output,[string]$cp,[string[]]$sources) {
    $options=@('-encoding','UTF-8','-proc:none','-d',$output)
    if($cp){$options+=@('-cp',$cp)}
    & $javac --release 25 @options @sources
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
$loader=Join-Path $dist 'legacycore-loader-0.5.0.jar'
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
$metricsGame=Join-Path $build 'metrics-game'
New-Item -ItemType Directory -Force (Join-Path $metricsGame 'legacycore-mods') | Out-Null
Copy-Item -LiteralPath (Join-Path $dist 'frame-metrics.jar') -Destination (Join-Path $metricsGame 'legacycore-mods')
Copy-Item -LiteralPath (Join-Path $dist 'hello-mod.jar') -Destination (Join-Path $metricsGame 'legacycore-mods')
$previousPreference=$ErrorActionPreference; $ErrorActionPreference='Continue'
try { $metricOutput=& $java "-javaagent:$loader=$metricsGame" -cp "$fixture;$testclasses" dev.legacycore.test.MetricsFixture 2>&1; $metricCode=$LASTEXITCODE }
finally { $ErrorActionPreference=$previousPreference }
$metricText=$metricOutput | Out-String
Write-Host $metricText
if($metricCode -ne 0 -or $metricText -notmatch 'Frame window: 240 intervals.*p95.*p99.*ticks 241' -or $metricText -notmatch 'PASS: complete synthetic metrics window' -or $metricText -notmatch 'Hello from an independent mod!'){throw 'Metrics window or API v1 example did not publish expected output'}
if($PrismLibraries) {
    $gameJar=Join-Path $PrismLibraries 'com\mojang\minecraft\1.8.9\minecraft-1.8.9-client.jar'
    if(!(Test-Path -LiteralPath $gameJar)){throw 'Cached Minecraft 1.8.9 client JAR not found'}
    $probeGame=Join-Path $build 'probe-game'
    New-Item -ItemType Directory -Force (Join-Path $probeGame 'legacycore-mods') | Out-Null
    Copy-Item -LiteralPath (Join-Path $dist 'frame-metrics.jar') -Destination (Join-Path $probeGame 'legacycore-mods')
    $libs=@(Get-ChildItem -LiteralPath $PrismLibraries -Recurse -File -Filter *.jar | Where-Object { $_.FullName -notmatch '[\\/]com[\\/]mojang[\\/]minecraft[\\/]' } | ForEach-Object FullName)
    $probeCp=(@($testclasses,$gameJar)+$libs) -join [IO.Path]::PathSeparator
    & $java "-javaagent:$loader=$probeGame" -Xverify:all -cp $probeCp dev.legacycore.test.ClientClassProbe; Check
    & $java "-javaagent:$loader=$probeGame" '-Dlegacycore.skipWorldTransitionGc=true' -Xverify:all -cp "$loader;$probeCp" dev.legacycore.test.WorldGcProbe; Check
    & $java "-javaagent:$loader=$probeGame" '-Dlegacycore.clientOptimizations=true' '-Dlegacycore.profileChunks=true' -Xverify:all -cp "$loader;$probeCp" dev.legacycore.test.RenderProbe; Check
    $before = & $java -Xverify:all -cp "$loader;$probeCp" dev.legacycore.test.VisibilityProbe; Check
    $after = & $java "-javaagent:$loader=$probeGame" '-Dlegacycore.clientOptimizations=true' -Xverify:all -cp "$loader;$probeCp" dev.legacycore.test.VisibilityProbe; Check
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

exit 0
