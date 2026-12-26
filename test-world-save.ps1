param([switch]$CopyCurrentWorld,[switch]$DisableOptimizations,[switch]$Lan,[switch]$Legacy,[switch]$Java8,[switch]$Benchmark,[switch]$GlDebug,[switch]$Ffm,[switch]$Log4j,[switch]$MapTextureProbe,[switch]$ReleaseMapTextures,[switch]$GuardIntegratedShutdown,[switch]$ShutdownGuardProbe,[ValidateSet("None","Gson","Jna","GsonJna")][string]$Candidate="None",[int]$FpsCap=260,[int]$WarmupSeconds=5,[int]$MeasureSeconds=8,[string]$RunDirectory,[string]$Snapshot,[string]$DistributionDirectory)
$ErrorActionPreference='Stop'
$cacheRoot=& (Join-Path $PSScriptRoot 'cache-root.ps1')
if($MapTextureProbe -and ($Benchmark -or $Java8 -or $Lan)){throw "Map texture probe requires an isolated Java 25 offline world"}
if($Benchmark -and (!$CopyCurrentWorld -or $Lan -or $GlDebug)){throw 'Controlled benchmark requires a copy of the world, no LAN and no GL debug'}
if($Legacy -and ($Ffm -or $GlDebug)){throw 'FFM and GL debugging are modern-backend options'}
if($Java8 -and $Lan){throw 'The historical Java 8 runtime is restricted to offline tests'}
$root=$PSScriptRoot
$jdk=(Get-ChildItem "$cacheRoot\tools\jdk" -Directory | Select-Object -First 1).FullName
$java=Join-Path $jdk 'bin\java.exe'
if($Java8){
    if(!$Legacy){throw 'Java 8 is limited to the old LWJGL 2 baseline'}
    $java=Join-Path $env:APPDATA 'PrismLauncher\java\jre-legacy\bin\java.exe'
    $loader=Join-Path (Split-Path $root) 'LegacyCore-0.3.0\dist\legacycore-loader-0.3.0.jar'
    $metrics=Join-Path (Split-Path $root) 'LegacyCore-0.3.0\dist\frame-metrics.jar'
}else{
    $distribution=if($DistributionDirectory){[IO.Path]::GetFullPath($DistributionDirectory)}else{Join-Path $root 'dist'}
    $loader=Join-Path $distribution 'legacycore-loader-0.5.0.jar'
    $metrics=Join-Path $distribution 'frame-metrics.jar'
}
if($RunDirectory){$game=$RunDirectory;if(Test-Path $game){throw 'Run directory already exists'}}
else{$game=Join-Path $root ('build\save-smoke-'+[Guid]::NewGuid().ToString('N'))}
$classes=Join-Path $game 'test-classes'
New-Item -ItemType Directory -Force "$game\legacycore-mods",$classes | Out-Null
& "$jdk\bin\javac.exe" --release 8 -cp $loader -d $classes "$root\compat\tests\WorldSmokeMod.java"
if($LASTEXITCODE){throw 'World test compilation failed'}
@('id=world-smoke','version=1','api=2','entrypoint=dev.legacycore.test.WorldSmokeMod') | Set-Content "$classes\legacycore.properties"
& "$jdk\bin\jar.exe" --create --file "$game\legacycore-mods\world-smoke.jar" -C $classes .
if($LASTEXITCODE){throw 'World test packaging failed'}
Copy-Item $metrics "$game\legacycore-mods"
if($CopyCurrentWorld){
    New-Item -ItemType Directory -Force "$game\saves" | Out-Null
    if($Snapshot){$sourceWorld=Join-Path $Snapshot "world";$sourceOptions=Join-Path $Snapshot "options.txt"}else{
        $sourceInstance=Join-Path $root 'instance'
        if(!(Test-Path (Join-Path $sourceInstance 'saves/New World'))){$sourceInstance=Join-Path (Split-Path $root) 'LegacyCore-0.4.0/instance'}
        $sourceWorld=Join-Path $sourceInstance 'saves/New World';$sourceOptions=Join-Path $sourceInstance 'options.txt'
    }
    Copy-Item -LiteralPath $sourceWorld -Destination "$game\saves\LegacyCoreSmoke" -Recurse
    Copy-Item $sourceOptions "$game\options.txt"
    if($Benchmark){$opt=Get-Content "$game\options.txt" | Where-Object {$_ -notmatch '^(maxFps|enableVsync|pauseOnLostFocus|fullscreen):'};$opt+=@("maxFps:$FpsCap","enableVsync:false","pauseOnLostFocus:false","fullscreen:false");Set-Content "$game\options.txt" $opt}
}
$cp=@(Get-Content "$root\docs\CLIENT-LIBRARIES.txt" | Where-Object {$_ -and $_ -notmatch 'natives-windows' -and ($Legacy -or $_ -notmatch '^org/lwjgl/')} | ForEach-Object {Join-Path "$cacheRoot\runtime\libraries" $_})
if(!$Legacy){$cp+=@(Get-ChildItem "$cacheRoot\tools\lwjgl3" -Filter '*.jar' | ForEach-Object FullName)}
if($MapTextureProbe){
    $probeClasses=Join-Path $game 'map-probe-classes';New-Item -ItemType Directory -Force $probeClasses|Out-Null
    $compileCp=(@($loader)+@(Get-Content "$root/docs/CLIENT-LIBRARIES.txt"|Where-Object {$_ -match '^org/lwjgl/' -and $_ -notmatch 'natives-windows'}|ForEach-Object {Join-Path "$cacheRoot/runtime/libraries" $_})) -join ';'
    & "$jdk/bin/javac.exe" --release 25 -cp $compileCp -d $probeClasses "$root/compat/tests/MapTextureProbe.java"
    if($LASTEXITCODE){throw 'Map probe compilation failed'}
    @('id=map-texture-probe','version=1','api=2','entrypoint=dev.legacycore.test.MapTextureProbe')|Set-Content "$probeClasses/legacycore.properties"
    & "$jdk/bin/jar.exe" --create --file "$game/legacycore-mods/map-texture-probe.jar" -C $probeClasses .
    if($LASTEXITCODE){throw 'Map probe packaging failed'}
}
if($Candidate -ne "None" -or $Log4j){
    if($Java8){throw "Dependency candidates require Java 25"}
    $candidateDir=Join-Path $cacheRoot "tools\dependency-candidates"
    $names=@()
    if($Candidate -in @("Gson","GsonJna")){
        $cp=@($cp|Where-Object {$_ -notmatch '[\\/]gson[\\/]2\.2\.4[\\/]'})
        $names+="gson-2.15.0.jar"
    }
    if($Candidate -in @("Jna","GsonJna")){
        $cp=@($cp|Where-Object {$_ -notmatch '[\\/]net[\\/]java[\\/]dev[\\/]jna[\\/]'})
        $names+=@("jna-5.19.1.jar","jna-platform-5.19.1.jar")
    }
    if($Log4j){
        $cp=@($cp|Where-Object {$_ -notmatch '[\\/]org[\\/]apache[\\/]logging[\\/]log4j[\\/]'})
        $names+=@('log4j-api-2.26.1.jar','log4j-core-2.26.1.jar')
    }
    foreach($name in $names){
        $line=Get-Content "$root\docs\DEPENDENCY-CANDIDATES-SHA256.txt"|Where-Object {$_ -like "*/$name"}|Select-Object -First 1
        if(!$line){throw "Unpinned candidate $name"}
        $hash,$rel=$line -split ' ',2
        $candidatePath=Join-Path $candidateDir $name
        if((Get-FileHash $candidatePath -Algorithm SHA256).Hash -ne $hash){throw "Candidate hash mismatch"}
        $cp+= $candidatePath
    }
}
$cp=$cp -join ';'
$optimized=(-not $DisableOptimizations).ToString().ToLowerInvariant()
$a=@('--enable-native-access=ALL-UNNAMED','--add-opens=java.base/java.nio=ALL-UNNAMED','-Xms512m','-Xmx4096m',"-XX:ErrorFile=$game\hs_err_pid%p.log","-javaagent:$loader=$game","-javaagent:$root\dist\legacycore-lwjgl3-compat.jar","-Djava.library.path=$cacheRoot\runtime\natives-lwjgl3","-Dlegacycore.clientOptimizations=$optimized",'-cp',$cp,'net.minecraft.client.main.Main','--username','LegacyCoreTest','--version','1.8.9','--gameDir',$game,'--assetsDir',"$cacheRoot\runtime\assets",'--assetIndex','1.8','--uuid','00000000000000000000000000000000','--accessToken','0','--userProperties','{}','--userType','legacy','--width','960','--height','540')
if($Java8){$a=@($a | Where-Object {$_ -notlike "--enable-native-access=*" -and $_ -notlike "--add-opens=*"})}
if($Benchmark){$a=@("-Dlegacycore.test.benchmark=true","-Dlegacycore.test.warmupSeconds=$WarmupSeconds","-Dlegacycore.test.measureSeconds=$MeasureSeconds")+$a}
if($Legacy){$a=@($a | Where-Object {$_ -notlike "*legacycore-lwjgl3-compat.jar"} | ForEach-Object {$_.Replace("natives-lwjgl3","natives")})}
if($Lan){$a=@("-Dlegacycore.test.lan=true")+$a}
if($GlDebug){$a=@("-Dlegacycore.glDebug=true")+$a}
if($Ffm){$a=@("-Dorg.lwjgl.system.memoryBackend=ffm")+$a}
if($MapTextureProbe -or $ReleaseMapTextures){$a=@("-Dlegacycore.releaseMapTextures=$($ReleaseMapTextures.ToString().ToLowerInvariant())")+$a}
if($ShutdownGuardProbe -and (!$GuardIntegratedShutdown -or $Java8 -or $Benchmark)){throw "Shutdown guard probe requires guarded Java 25 disposable world"}
if($ShutdownGuardProbe){$a=@("-Dlegacycore.test.shutdownGuard=true")+$a}
if($GuardIntegratedShutdown){$a=@("-Dlegacycore.guardIntegratedShutdown=true")+$a}
if($Log4j){$a=@("-javaagent:$root/dist/legacycore-log4j-compat.jar")+$a}
$quoted=$a | ForEach-Object {'"'+$_+'"'}
$log="$game\stdout.log";$err="$game\stderr.log"
$testStart=Get-Date
$proc=Start-Process -FilePath $java -ArgumentList ($quoted -join ' ') -WorkingDirectory $game -RedirectStandardOutput $log -RedirectStandardError $err -WindowStyle Hidden -PassThru
Write-Host "World test: $game"
if(!$proc.WaitForExit(55000)){$proc.Kill();$proc.WaitForExit();Set-Content "$game\result.txt" "TIMEOUT";throw "Timed out waiting for graceful game exit: $game"}
$exit=$proc.ExitCode
Set-Content "$game\result.txt" "EXIT=$exit"
Write-Host "Game exit code: $exit"
Get-Content $log -Tail 18
Get-Content $err | Select-String 'WORLD SMOKE|PASS:|Exception|Error'
if($exit -ne 0 -or (Get-Content $err -Raw) -notmatch 'PASS: saved world and rendered main menu' -or !(Test-Path "$game\saves\LegacyCoreSmoke\level.dat")){throw "Save and Quit regression failed. See $game"}
if((Get-Item "$game\saves\LegacyCoreSmoke\level.dat").LastWriteTime -lt $testStart){throw "World save timestamp was not updated"}
if($MapTextureProbe -and (Get-Content $err -Raw) -notmatch 'PASS: map texture lifecycle'){throw "Map texture probe did not pass: $game"}
if($ShutdownGuardProbe -and (Get-Content $err -Raw) -notmatch "PASS: real terminated integrated-server queue guard"){throw "Shutdown guard probe did not pass: $game"}
Add-Content "$game\result.txt" 'PASS'
Write-Host 'PASS: Save and Quit, main menu rendering, updated level.dat and graceful shutdown'








