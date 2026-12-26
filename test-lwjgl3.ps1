param([string]$JavaHome=$env:JAVA_HOME)
$ErrorActionPreference='Stop'
$cacheRoot=& (Join-Path $PSScriptRoot 'cache-root.ps1')
Set-Location $PSScriptRoot
if (!$JavaHome) { $JavaHome = (Get-ChildItem "$cacheRoot\tools\jdk" -Directory | Select-Object -First 1).FullName }
$java = Join-Path $JavaHome 'bin\java.exe'
$javac = Join-Path $JavaHome 'bin\javac.exe'
$dir = Join-Path $cacheRoot 'tools\lwjgl3'
New-Item -ItemType Directory -Force $dir | Out-Null
$jars = foreach ($line in Get-Content 'docs\LWJGL3-SHA256.txt') {
    $name,$sha = $line -split ' '
    $artifact = $name -replace '-3\.4\.3.*$',''
    $path = Join-Path $dir $name
    if (!(Test-Path -LiteralPath $path)) { Invoke-WebRequest "https://repo.maven.apache.org/maven2/org/lwjgl/$artifact/3.4.3/$name" -OutFile $path }
    if ((Get-FileHash -LiteralPath $path).Hash -ne $sha) { throw "Dependency hash mismatch: $name" }
    $path
}
$out = Join-Path $PSScriptRoot 'build\lwjgl3-probe'
New-Item -ItemType Directory -Force $out | Out-Null
$cp = $jars -join [IO.Path]::PathSeparator
& $javac --release 25 -cp $cp -d $out 'tests\lwjgl3\Lwjgl3Probe.java'
if ($LASTEXITCODE) { throw 'LWJGL 3 probe compilation failed' }
& $java --enable-native-access=ALL-UNNAMED -cp "$out;$cp" Lwjgl3Probe
if ($LASTEXITCODE) { throw 'LWJGL 3 probe failed' }
