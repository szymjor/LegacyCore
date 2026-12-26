param([Parameter(Mandatory)][string]$Batch)
$ErrorActionPreference='Stop'
function Metrics([long[]]$Samples){
    if(!$Samples.Count){return}
    [array]::Sort($Samples)
    $n=$Samples.Count
    $sum=0.0;$h16=0;$h33=0;$h50=0
    foreach($x in $Samples){$sum+=$x;if($x -gt 16666667){$h16++};if($x -gt 33333333){$h33++};if($x -gt 50000000){$h50++}}
    $nWorst=[math]::Max(1,[math]::Ceiling($n/100));$worst=0.0
    for($i=$n-$nWorst;$i -lt $n;$i++){$worst+=$Samples[$i]}
    [pscustomobject]@{Frames=$n;Seconds=[math]::Round($sum/1e9,3);FPS=[math]::Round($n*1e9/$sum,2);MeanMs=[math]::Round($sum/$n/1e6,3);P95Ms=[math]::Round($Samples[[math]::Ceiling($n*0.95)-1]/1e6,3);P99Ms=[math]::Round($Samples[[math]::Ceiling($n*0.99)-1]/1e6,3);OnePercentLowFPS=[math]::Round($nWorst*1e9/$worst,2);MaxMs=[math]::Round($Samples[$n-1]/1e6,3);H16=$h16;H33=$h33;H50=$h50;H16Per1000=[math]::Round($h16*1000/$n,3)}
}
$runs=Import-Csv "$Batch\runs.csv"
$all=@()
$results=@()
foreach($r in $runs){
    $path=Join-Path $r.Directory 'frame-intervals-ns.csv'
    if($r.Passed -ne 'True' -or !(Test-Path $path)){continue}
    $v=[long[]]@(Get-Content $path | Select-Object -Skip 1)
    $m=Metrics $v
    $all+= [pscustomobject]@{Run=$r;Samples=$v;FPS=$m.FPS}
    $results+= [pscustomobject]([ordered]@{Name=$r.Name;Configuration=$r.Configuration;FpsCap=$r.FpsCap;Round=$r.Round}+@{})
    foreach($p in $m.PSObject.Properties){$results[-1]|Add-Member -NotePropertyName $p.Name -NotePropertyValue $p.Value}
}
$results|Export-Csv "$Batch\per-run.csv" -NoTypeInformation
$summary=@()
foreach($g in ($all|Group-Object {$_.Run.Configuration+':'+$_.Run.FpsCap})){
    $list=[System.Collections.Generic.List[long]]::new()
    foreach($entry in $g.Group){$list.AddRange([long[]]$entry.Samples)}
    $m=Metrics $list.ToArray()
    $fps=($g.Group.FPS|Measure-Object -Minimum -Maximum)
    $row=[pscustomobject]@{Configuration=$g.Group[0].Run.Configuration;FpsCap=$g.Group[0].Run.FpsCap;Runs=$g.Count;MinRunFPS=$fps.Minimum;MaxRunFPS=$fps.Maximum}
    foreach($p in $m.PSObject.Properties){$row|Add-Member -NotePropertyName $p.Name -NotePropertyValue $p.Value}
    $summary+=$row
}
$summary|Export-Csv "$Batch\summary.csv" -NoTypeInformation
$summary|Format-Table Configuration,FpsCap,Runs,FPS,P95Ms,P99Ms,OnePercentLowFPS,MaxMs,H16,H33,H50,MinRunFPS,MaxRunFPS -AutoSize
