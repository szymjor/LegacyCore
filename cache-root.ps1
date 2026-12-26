# Local caches take precedence; the development workspace reuses the pinned 0.4.0 cache.
if((Test-Path (Join-Path $PSScriptRoot 'tools')) -and (Test-Path (Join-Path $PSScriptRoot 'runtime'))){return $PSScriptRoot}
$shared=Join-Path (Split-Path $PSScriptRoot) 'LegacyCore-0.4.0'
if(!(Test-Path (Join-Path $shared 'tools')) -or !(Test-Path (Join-Path $shared 'runtime'))){throw 'Missing pinned LegacyCore development cache. Provide tools and runtime or restore the 0.4.0 reference cache.'}
return $shared
