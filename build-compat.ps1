param([string]$JavaHome=$env:JAVA_HOME)
$ErrorActionPreference='Stop'
$cacheRoot=& (Join-Path $PSScriptRoot 'cache-root.ps1')
Set-Location $PSScriptRoot
if(!$JavaHome){$JavaHome=(Get-ChildItem "$cacheRoot\tools\jdk" -Directory|Select-Object -First 1).FullName}
$javac=Join-Path $JavaHome 'bin\javac.exe'
$jar=Join-Path $JavaHome 'bin\jar.exe'
$loader=Join-Path $PSScriptRoot 'dist\legacycore-loader-0.5.0.jar'
if(!(Test-Path $loader)){throw 'Build LegacyCore first.'}
$dir=Join-Path $cacheRoot 'tools\lwjgl3'
New-Item -ItemType Directory -Force $dir|Out-Null
$jars=foreach($line in Get-Content 'docs\LWJGL3-SHA256.txt'){
    $name,$sha=$line -split ' '
    $artifact=$name -replace '-3\.4\.3.*$',''
    $path=Join-Path $dir $name
    if(!(Test-Path -LiteralPath $path)){Invoke-WebRequest "https://repo.maven.apache.org/maven2/org/lwjgl/$artifact/3.4.3/$name" -OutFile $path}
    if((Get-FileHash -LiteralPath $path).Hash -ne $sha){throw "LWJGL hash mismatch: $name"}
    $path
}
$out=Join-Path $PSScriptRoot ('build\compat-'+[Guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Force $out|Out-Null
$cp=(@($loader)+$jars)-join [IO.Path]::PathSeparator
$sources=@(Get-ChildItem 'compat\src\main\java' -Recurse -Filter *.java|ForEach-Object FullName)
& $javac --release 25 -cp $cp -d $out @sources
if($LASTEXITCODE){throw 'Compatibility compilation failed'}
New-Item -ItemType Directory -Force (Join-Path $out 'META-INF\licenses')|Out-Null
Copy-Item 'compat\licenses\*' (Join-Path $out 'META-INF\licenses')
$manifest=Join-Path $out 'META-INF\MANIFEST.MF'
"Manifest-Version: 1.0`r`nPremain-Class: dev.legacycore.compat.CompatibilityAgent`r`n`r`n"|Set-Content -NoNewline $manifest
& $jar --create --file (Join-Path $PSScriptRoot 'dist\legacycore-lwjgl3-compat.jar') --manifest $manifest -C $out .
if($LASTEXITCODE){throw 'Compatibility packaging failed'}
Write-Host 'PASS: LWJGL 3 compatibility agent built'
