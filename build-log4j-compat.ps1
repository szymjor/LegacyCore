param([string]$OutputJar=(Join-Path $PSScriptRoot 'dist/legacycore-log4j-compat.jar'))
$ErrorActionPreference='Stop'
$cacheRoot=& (Join-Path $PSScriptRoot 'cache-root.ps1')
$root=$PSScriptRoot
$jdk=(Get-ChildItem "$cacheRoot/tools/jdk" -Directory | Select-Object -First 1).FullName
$asm=Join-Path $cacheRoot 'tools/asm-9.11.1.jar'
if((Get-FileHash $asm).Hash -ne 'AE4E6E10D59D0A1500317764B21881AD883F8550E33C66E6142F7032C6FB566C'){throw 'ASM checksum mismatch'}
$jars=foreach($name in @('log4j-api-2.26.1.jar','log4j-core-2.26.1.jar')){
    $hash,$rel=(Get-Content "$root/docs/DEPENDENCY-CANDIDATES-SHA256.txt"|Where-Object {$_ -like "*/$name"}) -split ' ',2
    $file=Join-Path "$cacheRoot/tools/dependency-candidates" $name
    if(!$hash -or (Get-FileHash $file).Hash -ne $hash){throw "Candidate checksum mismatch: $name"}
    $file
}
$stage=Join-Path $root ('build/log4j-agent-'+[guid]::NewGuid().ToString('N'))
$classes=Join-Path $stage 'classes'
New-Item -ItemType Directory -Force $classes|Out-Null
& "$jdk/bin/javac.exe" --release 25 -proc:none -cp ((@($asm)+$jars)-join ';') -d $classes "$root/log4j-compat/src/LayoutAgent.java" "$root/log4j-compat/src/LayoutBridge.java"
if($LASTEXITCODE){throw 'Log4j compatibility compilation failed'}
# Self-contained ASM, so the shim can be tested independently of the loader.
Add-Type -AssemblyName System.IO.Compression.FileSystem
$dep=Join-Path $stage 'asm'
[IO.Compression.ZipFile]::ExtractToDirectory($asm,$dep)
Copy-Item -LiteralPath "$dep/org" -Destination $classes -Recurse
New-Item -ItemType Directory -Force "$classes/META-INF/licenses"|Out-Null
Copy-Item "$root/third-party/ASM-LICENSE.txt" "$classes/META-INF/licenses/ASM-LICENSE.txt"
$manifest=Join-Path $stage 'manifest.mf'
[IO.File]::WriteAllText($manifest,"Manifest-Version: 1.0`r`nPremain-Class: dev.legacycore.log4j.LayoutAgent`r`n`r`n",[Text.UTF8Encoding]::new($false))
& "$jdk/bin/jar.exe" --create --file $OutputJar --manifest $manifest -C $classes .
if($LASTEXITCODE){throw 'Log4j compatibility packaging failed'}
Write-Host "PASS: Log4j compatibility agent built: $OutputJar"
