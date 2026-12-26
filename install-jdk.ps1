param()
$ErrorActionPreference='Stop'
$cacheRoot=& (Join-Path $PSScriptRoot 'cache-root.ps1')
$root=Join-Path $cacheRoot 'tools'
$dir=Join-Path $root 'jdk'
$target=Join-Path $dir 'jdk-25.0.5.1+2'
if(Test-Path (Join-Path $target 'bin\javac.exe')) { Write-Host "JDK already installed: $target"; return }
New-Item -ItemType Directory -Force $dir | Out-Null
$name='OpenJDK25U-jdk_x64_windows_hotspot_25.0.5.1_2.zip'
$zip=Join-Path $root $name
$url='https://github.com/adoptium/temurin25-binaries/releases/download/jdk-25.0.5.1%2B2/'+$name
if(!(Test-Path -LiteralPath $zip)){Invoke-WebRequest -Uri $url -OutFile $zip}
if((Get-FileHash -LiteralPath $zip).Hash -ne '849D380AB0A64D9098E7D3A2DE28BEB73841C3B255C8284F019CCD8748C5EB5B'){throw 'Temurin JDK SHA-256 mismatch.'}
Expand-Archive -LiteralPath $zip -DestinationPath $dir
Write-Host "Installed $target"
