# Building the Rust launcher (0.5.0)

The native Windows launcher is written in Rust. From the 0.5.0 project root:

```powershell
.\build.ps1
.\build-launcher.ps1
```

The portable build script resolves the existing pinned tools/runtime cache with `cache-root.ps1`, uses the Rust distribution's self-contained Windows GNU linker and the matching LLVM dlltool, builds with the locked offline Cargo dependency set, runs the Rust unit tests, and copies the verified executable into the current version's `dist/`. `-SkipTests` is for an already-tested unchanged build only, not a release. The shared Cargo build cache is reusable and may contain output from either development version; the archived 0.4.0 distribution is never overwritten by the 0.5.0 build. The current version's executable, loader, tests, and game instance are independent. No compiler is needed to run the prebuilt EXE.