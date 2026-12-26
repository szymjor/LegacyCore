param([string]$CandidateDir)
$ErrorActionPreference='Stop'
$cacheRoot=& (Join-Path $PSScriptRoot 'cache-root.ps1')
if(!$CandidateDir){$CandidateDir=Join-Path $cacheRoot 'tools\dependency-candidates'}
$root=$PSScriptRoot
$jdk=(Get-ChildItem "$cacheRoot\tools\jdk" -Directory | Select-Object -First 1).FullName
$stage=Join-Path $root ('build\dependency-audit-'+(Get-Date -Format yyyyMMdd-HHmmss))
New-Item -ItemType Directory -Force $stage|Out-Null
$asm=Join-Path $cacheRoot 'tools\asm-9.11.1.jar'
& "$jdk\bin\javac.exe" --release 25 -cp $asm -d $stage "$root\compat\tests\DependencyAudit.java"
if($LASTEXITCODE){throw 'Dependency audit compilation failed'}
foreach($line in Get-Content "$root\docs\DEPENDENCY-CANDIDATES-SHA256.txt"){
    $hash,$rel=$line -split ' ',2
    $path=Join-Path $CandidateDir (Split-Path $rel -Leaf)
    if((Get-FileHash $path -Algorithm SHA256).Hash -ne $hash){throw "Candidate hash mismatch: $rel"}
}
$base=@(Get-Content "$root\docs\CLIENT-LIBRARIES.txt" | Where-Object {$_ -and $_ -notmatch 'natives-windows'} | ForEach-Object {Join-Path "$cacheRoot\runtime\libraries" $_})
$cases=@(
@{Name='gson';Prefix='com/google/gson/';Exclude='[\\/]gson[\\/]2\.2\.4[\\/]';Pattern='^gson-'},
@{Name='guava';Prefix='com/google/common/';Exclude='[\\/]guava[\\/]17\.0[\\/]';Pattern='^(guava|failureaccess)-'},
@{Name='jna';Prefix='com/sun/jna/';Exclude='[\\/]net[\\/]java[\\/]dev[\\/]jna[\\/]';Pattern='^jna-'},
@{Name='log4j';Prefix='org/apache/logging/log4j/';Exclude='[\\/]org[\\/]apache[\\/]logging[\\/]log4j[\\/]';Pattern='^log4j-'},
@{Name='netty';Prefix='io/netty/';Exclude='[\\/]io[\\/]netty[\\/]netty-all[\\/]';Pattern='^netty-'}
)
foreach($case in $cases){
    $other=@($base|Where-Object {$_ -notmatch $case.Exclude})
    $candidate=@(Get-ChildItem $CandidateDir -Filter '*.jar' | Where-Object Name -match $case.Pattern | ForEach-Object FullName)
    if(!$candidate.Count){Write-Warning "Missing candidates for $($case.Name)";continue}
    Write-Host "=== $($case.Name) ==="
    & "$jdk\bin\java.exe" -cp "$stage;$asm" DependencyAudit $case.Prefix @candidate @other -- @other | Tee-Object "$stage\$($case.Name).txt"
    if($LASTEXITCODE){throw "Dependency audit failed for $($case.Name)"}
}
Write-Host "Audit output: $stage"

