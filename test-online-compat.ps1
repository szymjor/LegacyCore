param([string]$Server,[string]$LoaderJar)
$ErrorActionPreference='Stop'
$cacheRoot=& (Join-Path $PSScriptRoot 'cache-root.ps1')
$root=$PSScriptRoot
$jdk=(Get-ChildItem "$cacheRoot/tools/jdk" -Directory|Select-Object -First 1).FullName
$java="$jdk/bin/java.exe";$javac="$jdk/bin/javac.exe"
$batch=Join-Path $root ('build/online-compat-'+(Get-Date -Format 'yyyyMMdd-HHmmss'))
$out=(New-Item -ItemType Directory -Force "$batch/classes").FullName
$loader=if($LoaderJar){[IO.Path]::GetFullPath($LoaderJar)}else{Join-Path $root 'dist/legacycore-loader-0.5.0.jar'}
$compat=Join-Path $root 'dist/legacycore-lwjgl3-compat.jar'
$all=@(Get-Content "$root/docs/CLIENT-LIBRARIES.txt" | Where-Object {$_ -and $_ -notmatch 'natives-windows'})
$protected=@($all|Where-Object {$_ -match 'minecraft-1.8.9-client|/authlib/|/netty/|netty-all/|librarylwjglopenal|soundsystem|twitch-6.5|realms-1.7.59'}|ForEach-Object {Join-Path "$cacheRoot/runtime/libraries" $_})
& $javac --release 25 -cp "$loader;$compat" -d $out "$root/compat/tests/ProtocolAudit.java" "$root/compat/tests/StatusProbe.java"
if($LASTEXITCODE){throw 'Audit compilation failed'}
& $java -cp "$out;$loader;$compat" dev.legacycore.bootstrap.ProtocolAudit @protected 2>&1 | Tee-Object "$batch/protocol-audit.log"
if($LASTEXITCODE){throw 'Protocol transformation audit failed'}
if(!$Server){Write-Host "PASS: static protocol audit. Results: $batch";return}
# The actual vanilla server-list pinger only uses STATUS (protocol 47), not LOGIN.
# No authentication data, player identities, chat or commands are sent.
$configs=@(
@{Name='vanilla-lwjgl2';Modern=$false;Optimized=$false;Agent=$false},
@{Name='lwjgl2-fixes-off';Modern=$false;Optimized=$false;Agent=$true},
@{Name='lwjgl2-fixes-on';Modern=$false;Optimized=$true;Agent=$true},
@{Name='lwjgl3-fixes-off';Modern=$true;Optimized=$false;Agent=$true},
@{Name='lwjgl3-fixes-on';Modern=$true;Optimized=$true;Agent=$true}
)
$rows=@()
foreach($c in $configs){
    $game=(New-Item -ItemType Directory -Force "$batch/$($c.Name)").FullName
    $libs=@($all|Where-Object {!$c.Modern -or $_ -notmatch '^org/lwjgl/'}|ForEach-Object {Join-Path "$cacheRoot/runtime/libraries" $_})
    if($c.Modern){$libs+=@(Get-ChildItem "$cacheRoot/tools/lwjgl3" -Filter *.jar|ForEach-Object FullName)}
    $cp=(@($out)+$libs)-join ';'
    $nativeDir=Join-Path "$cacheRoot/runtime" $(if($c.Modern){'natives-lwjgl3'}else{'natives'})
    $a=@('--enable-native-access=ALL-UNNAMED','--add-opens=java.base/java.nio=ALL-UNNAMED',"-Djava.library.path=$nativeDir")
    if($c.Agent){$a+=@("-javaagent:$loader=$game","-Dlegacycore.clientOptimizations=$($c.Optimized.ToString().ToLowerInvariant())")}
    if($c.Modern){$a+= "-javaagent:$compat";if($c.Agent){$a+='-Dlegacycore.guardIntegratedShutdown=true'}}
    $a+=@('-cp',$cp,'dev.legacycore.test.StatusProbe',$Server)
    Write-Host "=== $($c.Name) ==="
    Push-Location $game
    try {& $java @a 2>&1 | Tee-Object "$game/status.log"; $code=$LASTEXITCODE} finally {Pop-Location}
    $result=(Get-Content "$game/status.log"|Where-Object {$_ -match '^PASS: vanilla status handshake/pong'}|Select-Object -First 1)
    $rows += [pscustomobject]@{Configuration=$c.Name;ExitCode=$code;Result=$result}
    $rows | Export-Csv "$batch/status-results.csv" -NoTypeInformation
}
$rows|Format-Table -AutoSize
Write-Host "Results: $batch"
if($rows|Where-Object ExitCode -ne 0){throw 'One or more status tests failed'}
