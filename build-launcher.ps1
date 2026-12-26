param([switch]$SkipTests)
$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
$cache=& (Join-Path $PSScriptRoot 'cache-root.ps1')
$toolchain=Join-Path $cache 'tools/rustup/toolchains/stable-x86_64-pc-windows-gnu'
$bin=Join-Path $toolchain 'bin'
$selfbin=Join-Path $toolchain 'lib/rustlib/x86_64-pc-windows-gnu/bin/self-contained'
$mingw=Join-Path $cache 'tools/llvm-mingw/llvm-mingw-20261215-ucrt-x86_64/bin'
$variables=@('CARGO_HOME','RUSTUP_HOME','PATH','CARGO_TARGET_X86_64_PC_WINDOWS_GNU_LINKER','RUSTC','RUSTFLAGS','CARGO_TARGET_DIR')
$original=@{};foreach($name in $variables){$original[$name]=[Environment]::GetEnvironmentVariable($name,'Process')}
try{
    $env:CARGO_HOME=Join-Path $cache 'tools/cargo'
    $env:RUSTUP_HOME=Join-Path $cache 'tools/rustup'
    $env:PATH="$bin;$mingw;$selfbin;$env:PATH"
    $env:CARGO_TARGET_X86_64_PC_WINDOWS_GNU_LINKER=Join-Path $selfbin 'x86_64-w64-mingw32-gcc.exe'
    $env:RUSTC=Join-Path $bin 'rustc.exe'
    $env:RUSTFLAGS="-C link-self-contained=yes -C dlltool=$mingw/llvm-dlltool.exe"
    $env:CARGO_TARGET_DIR=Join-Path $cache 'launcher/target'
    if(!$SkipTests){& "$bin/cargo.exe" test --offline --locked --manifest-path launcher/Cargo.toml;if($LASTEXITCODE){throw 'Launcher tests failed'}}
    & "$bin/cargo.exe" build --release --offline --locked --manifest-path launcher/Cargo.toml
    if($LASTEXITCODE){throw 'Launcher build failed'}
    $source=Join-Path $env:CARGO_TARGET_DIR 'release/legacycore-launcher.exe'
    $target=Join-Path $PSScriptRoot 'dist/legacycore-launcher.exe'
    Copy-Item -LiteralPath $source -Destination $target -ErrorAction Stop
    if((Get-FileHash $source).Hash -ne (Get-FileHash $target).Hash){throw 'Launcher distribution checksum mismatch'}
    Write-Host "Built and verified $target"
}finally{foreach($name in $variables){[Environment]::SetEnvironmentVariable($name,$original[$name],'Process')}}
