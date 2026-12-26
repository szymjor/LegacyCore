# Building the Rust launcher with the portable development toolchain

The launcher itself is a Windows executable written entirely in Rust and does not invoke PowerShell. PowerShell is used here only to set compiler environment variables.

This workspace has Rust 1.101.0 (stable, Windows GNU) installed under `tools/rustup`, with a local Cargo home. LLVM-MinGW 20261215 supplies `dlltool.exe`; the compiler uses the Rust distribution's self-contained LLD linker.

```powershell
$root = (Get-Location).Path # from LegacyCore-0.4.0
$env:RUSTUP_HOME = Join-Path $root 'tools\rustup'
$env:CARGO_HOME = Join-Path $root 'tools\cargo'
$env:PATH = (Join-Path $root 'tools\llvm-mingw\llvm-mingw-20261215-ucrt-x86_64\bin') + ';' + $env:PATH
$env:RUSTFLAGS = '-C linker=rust-lld -C linker-flavor=ld.lld -C link-self-contained=yes'
$rustup = Join-Path $env:CARGO_HOME 'bin\rustup.exe'
Set-Location launcher
& $rustup run stable-x86_64-pc-windows-gnu cargo test --locked
& $rustup run stable-x86_64-pc-windows-gnu cargo build --release --locked
Copy-Item target/release/legacycore-launcher.exe ../dist/ -Force
```

A normal preinstalled Windows MSVC Rust toolchain may use `cargo build --release --locked` without these environment variables. The portable toolchain is a development convenience; no compiler is required to run the prebuilt EXE.

The LLVM-MinGW archive was downloaded from the upstream 20261215 GitHub release and validated with SHA-256 `3a8a99a53ba23f48e8f9c41214e3170a97aeb1b0b7d9dd2eb4e2c514669a2797`.
