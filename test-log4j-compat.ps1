$ErrorActionPreference='Stop'
$cacheRoot=& (Join-Path $PSScriptRoot 'cache-root.ps1')
$root=$PSScriptRoot
$jdk=(Get-ChildItem "$cacheRoot/tools/jdk" -Directory | Select-Object -First 1).FullName
$stage=Join-Path $root ('build/log4j-probe-'+(Get-Date -Format yyyyMMdd-HHmmss))
$classes=Join-Path $stage 'classes'
New-Item -ItemType Directory -Force $classes|Out-Null
$base=@(Get-Content "$root/docs/CLIENT-LIBRARIES.txt"|Where-Object {$_ -match 'authlib/|minecraft-1.8.9-client|log4j/'}|ForEach-Object {Join-Path "$cacheRoot/runtime/libraries" $_})
$modern=@($base|Where-Object {$_ -notmatch '[\\/]log4j[\\/]'} )
foreach($name in @('log4j-api-2.26.1.jar','log4j-core-2.26.1.jar')){
    $hash,$rel=(Get-Content "$root/docs/DEPENDENCY-CANDIDATES-SHA256.txt"|Where-Object {$_ -like "*/$name"}) -split ' ',2
    $file=Join-Path "$cacheRoot/tools/dependency-candidates" $name
    if(!$hash -or (Get-FileHash $file).Hash -ne $hash){throw "Candidate checksum mismatch: $name"}
    $modern+=$file
}
& "$jdk/bin/javac.exe" --release 25 -proc:none -cp ($base -join ';') -d $classes "$root/log4j-compat/tests/LayoutProbe.java"
if($LASTEXITCODE){throw 'Probe compilation failed'}
foreach($mode in @('original','modern')){
    $dir=Join-Path $stage $mode;New-Item -ItemType Directory -Force $dir|Out-Null
    $a=@('-Xverify:all');if($mode -eq 'modern'){$a+="-javaagent:$root/dist/legacycore-log4j-compat.jar";$cp=$modern}else{$cp=$base}
    $a+=@('-cp',((@($classes)+$cp)-join ';'),'LayoutProbe',$mode)
    Push-Location $dir
    try { & "$jdk/bin/java.exe" @a *> "$dir/probe.log"; $code=$LASTEXITCODE } finally {Pop-Location}
    Get-Content "$dir/probe.log" -Tail 14
    if($code -or (Get-Content "$dir/probe.log" -Raw) -notmatch 'PASS: layout, exception policy, queue, original config'){throw "Probe failed: $dir"}
    if(!(Test-Path "$dir/logs/latest.log") -or (Get-Content "$dir/logs/latest.log" -Raw) -notmatch 'LEGACYCORE_CONFIG_PROBE'){throw "Rolling logfile missing: $dir"}
}
$a=(Select-String -Path "$stage/original/probe.log" -Pattern 'LAYOUT DIGEST:').Line
$b=(Select-String -Path "$stage/modern/probe.log" -Pattern 'LAYOUT DIGEST:').Line
if($a -ne $b){throw 'Layout parity digest mismatch'}
Write-Host "PASS: original/candidate layout parity, queue and rolling log; $stage"
# Intentionally reject the old class with the modern-only agent in an isolated child JVM.
# No world or credentials are loaded; crash dump generation is disabled.
& "$jdk/bin/java.exe" '-XX:-CreateCoredumpOnCrash' "-XX:ErrorFile=$stage/negative-hs_err_pid%p.log" "-javaagent:$root/dist/legacycore-log4j-compat.jar" -cp ($base -join ';') -version *> "$stage/negative-fingerprint.log"
$code=$LASTEXITCODE
$negative=Get-Content "$stage/negative-fingerprint.log" -Raw
if($code -eq 0 -or $negative -notmatch 'Unexpected PatternLayout fingerprint' -or $negative -notmatch 'refusing startup'){throw 'Negative fingerprint test failed'}
Write-Host "PASS: wrong Log4j fingerprint rejected, exit=$code"
