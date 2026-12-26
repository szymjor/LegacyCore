param([int]$Repeats=3,[int]$WarmupSeconds=5,[int]$MeasureSeconds=8,[switch]$SkipJava8)
$ErrorActionPreference='Stop'
$root=$PSScriptRoot
$batch=Join-Path $root ('build\benchmark-'+(Get-Date -Format 'yyyyMMdd-HHmmss'))
$snapshot=Join-Path $batch 'snapshot'
New-Item -ItemType Directory -Force $snapshot | Out-Null
$sourceInstance=Join-Path $root 'instance'
if(!(Test-Path (Join-Path $sourceInstance 'saves/New World'))){$sourceInstance=Join-Path (Split-Path $root) 'LegacyCore-0.4.0/instance'}
Copy-Item -LiteralPath "$sourceInstance\saves\New World" -Destination "$snapshot\world" -Recurse
Copy-Item "$sourceInstance\options.txt" "$snapshot\options.txt"
$configs=@(
@{Name='j25-l2-off';Legacy=$true;DisableOptimizations=$true},
@{Name='j25-l3-off';DisableOptimizations=$true},
@{Name='j25-l2-on';Legacy=$true},
@{Name='j25-l3-on'}
)
if(!$SkipJava8){$configs=@(@{Name='j8-l2-off';Java8=$true;Legacy=$true;DisableOptimizations=$true})+$configs}
$rows=@()
for($round=1;$round -le $Repeats;$round++){
    # Reverse alternate rounds to reduce fixed-order bias.
    $ordered=@($configs)
    if($round%2 -eq 0){[array]::Reverse($ordered)}
    foreach($config in $ordered){
        $args=@{};foreach($k in $config.Keys){if($k -ne 'Name'){$args[$k]=$config[$k]}}
        $name="$($config.Name)-r$round"
        $dir=Join-Path $batch $name
        Write-Host "=== $name ==="
        $passed=$false
        try{
            & "$root\test-world-save.ps1" @args -CopyCurrentWorld -Benchmark -WarmupSeconds $WarmupSeconds -MeasureSeconds $MeasureSeconds -Snapshot $snapshot -RunDirectory $dir
            $passed=$true
        }catch{Write-Warning "$name failed: $_"}
        $rows+= [pscustomobject]@{Name=$name;Configuration=$config.Name;Round=$round;FpsCap=260;Passed=$passed;Directory=$dir}
        $rows|Export-Csv "$batch\runs.csv" -NoTypeInformation
    }
}
foreach($config in $configs|Where-Object Name -in @('j25-l2-on','j25-l3-on')){
    $args=@{};foreach($k in $config.Keys){if($k -ne 'Name'){$args[$k]=$config[$k]}}
    $name="$($config.Name)-120";$dir=Join-Path $batch $name;$passed=$false
    try{& "$root\test-world-save.ps1" @args -CopyCurrentWorld -Benchmark -FpsCap 120 -WarmupSeconds $WarmupSeconds -MeasureSeconds $MeasureSeconds -Snapshot $snapshot -RunDirectory $dir;$passed=$true}catch{Write-Warning "$name failed: $_"}
    $rows+=[pscustomobject]@{Name=$name;Configuration=$config.Name;Round=1;FpsCap=120;Passed=$passed;Directory=$dir}
    $rows|Export-Csv "$batch\runs.csv" -NoTypeInformation
}
Write-Host "BENCHMARK BATCH: $batch"
