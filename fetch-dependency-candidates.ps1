$ErrorActionPreference='Stop'
$cacheRoot=& (Join-Path $PSScriptRoot 'cache-root.ps1')
$root=$PSScriptRoot
$dir=Join-Path $cacheRoot 'tools\dependency-candidates'
New-Item -ItemType Directory -Force $dir|Out-Null
foreach($line in Get-Content "$root\docs\DEPENDENCY-CANDIDATES-SHA256.txt"){
    $hash,$rel=$line -split ' ',2
    $path=Join-Path $dir (Split-Path $rel -Leaf)
    if(!(Test-Path $path)){Invoke-WebRequest -Uri "https://repo.maven.apache.org/maven2/$rel" -OutFile $path}
    if((Get-FileHash $path -Algorithm SHA256).Hash -ne $hash){throw "Candidate hash mismatch: $rel"}
    Write-Host "Verified $rel"
}
