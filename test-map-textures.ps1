param([switch]$BaselineOnly,[string]$DistributionDirectory)
$ErrorActionPreference='Stop'
$root=$PSScriptRoot;$stage=Join-Path $root ('build/map-textures-world-'+(Get-Date -Format yyyyMMdd-HHmmss));New-Item -ItemType Directory -Force $stage|Out-Null
$modes=if($BaselineOnly){@($false)}else{@($true)}
foreach($fixed in $modes){foreach($legacy in @($false,$true)){
    $backend=if($legacy){'lwjgl2'}else{'lwjgl3'};$name="$backend-$fixed";$game=Join-Path $stage $name
    Write-Host "START $name"
    & "$root/test-world-save.ps1" -MapTextureProbe -ReleaseMapTextures:$fixed -DisableOptimizations -DistributionDirectory $DistributionDirectory -Legacy:$legacy -RunDirectory $game *> "$stage/$name.log"
    Get-Content "$game/stdout.log"|Select-String '^CYCLE '
    Get-Content "$game/stderr.log"|Select-String 'PASS: map texture lifecycle'
    Add-Content "$stage/summary.txt" "PASS $name"
}}
Write-Host "Results: $stage"
