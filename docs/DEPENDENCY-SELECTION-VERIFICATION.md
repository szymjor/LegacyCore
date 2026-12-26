# Local dependency selection verification - 2026-12-26

Scope: development preview only; not a public release. Original library cache, distribution reference, user worlds and online dependencies remain intact. Gson 2.15.0 and JNA/JNA-platform 5.19.1 are disabled by default and isolated from authenticated play. Each experimental combination has a separate local instance.

## Results

- Rust: 8/8 tests passed, including all eight actual prepared classpaths (four selections � two backends), exact version exclusivity, pinned artifact checks, wrong-artifact rejection, online guard and existing authentication tests.
- Release-profile build with the locked, offline Rust toolchain: passed. All four `--prepare` selections and native `--ui-smoke` passed. Online candidate CLI selection and unknown flags were rejected; no network sign-in attempted by these checks.
- Local save regression (optimizations OFF): Gson + LWJGL 3, JNA + LWJGL 3, combined + LWJGL 2, combined + LWJGL 3: 4/4 passed; updated level.dat, menu render, exit 0. No OpenGL error markers detected in the test logs.
- New Rust launcher directly started Java 25 with both candidates on both graphics backends: 2/2 240-frame windows passed. These isolated startup probes intentionally stop the child after the frame marker, unlike the graceful save tests.
- Previous bytecode linkage audit remains applicable: Gson 19 types/68 members and JNA 16 types/40 members, zero missing direct references each; exact same pinned artifacts. No claim of exhaustive reflection, native ABI, serialization or multiplayer equivalence.

Evidence: `build/dependency-selection-20261226-125814/summary.txt` and per-case logs; launcher startup evidence in `build/dependency-launcher-smoke-gson-jna-lwjgl2/` and `build/dependency-launcher-smoke-gson-jna-lwjgl3/`.

## Reproduction

Use the portable build environment in `docs/RUST_BUILD.md` with `cargo test --locked --offline` and `cargo build --release --locked --offline`. Local tests require the prepared original runtime and candidate cache. Reproduce the save tests with `test-world-save.ps1 -Candidate Gson -DisableOptimizations`, then `-Candidate Jna`, then `-Candidate GsonJna` with and without `-Legacy`. Do not reuse existing run directories. Use `dist/legacycore-launcher.exe --smoke --gson --jna` and `--legacy-smoke --gson --jna` for the startup probes.

## Outstanding limitations

Microsoft/Minecraft application approval and authenticated gameplay remain blocked; the earlier intermittent LAN shutdown failure remains unresolved. Full release regression has not been rerun for this local-only milestone. No new performance or security guarantee is established. Log4j and Guava remain unchanged pending compatibility work; Netty and Authlib are unchanged.
