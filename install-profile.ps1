param([Parameter(Mandatory=$true)][string]$MinecraftRoot)
$ErrorActionPreference='Stop'
$root=(Resolve-Path -LiteralPath $MinecraftRoot).Path
$base=Join-Path $root 'versions\1.8.9'
if(!(Test-Path -LiteralPath (Join-Path $base '1.8.9.json')) -or !(Test-Path -LiteralPath (Join-Path $base '1.8.9.jar'))){throw 'First install and launch official Minecraft Java 1.8.9.'}
$id='legacycore-1.8.9-0.4.0'
$profile=Join-Path $root "versions\$id"
$lib=Join-Path $root 'libraries\dev\legacycore\loader\0.4.0'
$source=Join-Path $PSScriptRoot 'dist\legacycore-loader-0.4.0.jar'
if(!(Test-Path -LiteralPath $source)){throw 'Build distribution first.'}
$destination=Join-Path $lib 'loader-0.4.0.jar'
$json=Join-Path $profile "$id.json"
if((Test-Path -LiteralPath $json) -or (Test-Path -LiteralPath $destination)){throw 'Profile or library already exists; no files overwritten.'}
New-Item -ItemType Directory -Force $profile,$lib | Out-Null
Copy-Item -LiteralPath $source -Destination $destination
$data=[ordered]@{
  id=$id
  inheritsFrom='1.8.9'
  jar='1.8.9'
  type='release'
  mainClass='dev.legacycore.bootstrap.Bootstrap'
  libraries=@(@{name='dev.legacycore:loader:0.4.0'})
}
[IO.File]::WriteAllText($json,($data | ConvertTo-Json -Depth 10),[Text.UTF8Encoding]::new($false))
Write-Host "Profile $id created. Restart launcher and make a new installation using this version. Set a separate Game Directory and a Java 25 runtime (experimental; original game libraries may require compatibility patches)."

