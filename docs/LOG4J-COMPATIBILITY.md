# Log4j 2.26.1 local compatibility - 2026-12-26

A separate opt-in Java agent restores the removed five-argument `PatternLayout.createLayout` overload on the fingerprint-pinned Log4j core class. Existing Log4j methods, all game classes and the original Authlib and Netty jars are unchanged. The compatibility method uses the modern builder and original defaults. The old library remains the default; Microsoft sign-in rejects candidate selections before authentication. This is a local development milestone, not a public release.

## Verification

- Exact original/candidate layout output digest, explicit UTF-8 bytes, exception inclusion/suppression, actual Mojang queue appender (including null/default layout), original embedded configuration, actual console/queue/rolling file output: passed. Literal harmless message lookup not expanded on the candidate. Modern Log4j warns that package scanning and the old Queue plugin registration are deprecated; both still work in these tests.
- Wrong-version negative test initially exposed a JVM transformer rejection that could be ignored. An explicit successful-transformation check in `premain` fixes this. Retest against the old class: refused startup, exit 1. Final positive parity and final combined game save tests passed. No claim of comprehensive security certification.
- Rust 8/8 tests, all 16 prepared classpaths (eight dependency combinations � two backends): passed; no duplicate versions and original Authlib/Netty remain present. Online flag rejected before sign-in. Native UI smoke and locked offline release-profile build passed.
- Actual world saves: Log4j/LWJGL 3, combined Gson+JNA+Log4j/LWJGL 2, combined/LWJGL 3 (optimizations OFF), plus final hardened-agent combined/LWJGL 3 (optimizations ON): 4/4 passed, exit 0, updated save metadata, main menu and no GL error markers. Earlier startup frame smoke on both backends passed (2/2); the final guard was additionally verified with the layout probes and the final world save.
- Latest canonical development launcher was copied only after verification; prior Gson/JNA preview and pre-selection reference retained. A SHA-256 verified backup of the user's server-list file was created: `instance/servers.backup-20261226-131022.dat`. No public server connection, password submission or authenticated gameplay was performed.

Evidence: `build/log4j-probe-20261226-130937/` (positive and negative probes), `build/log4j-worlds-20261226-130707/summary.txt` and per-case logs. Historical initial negative test evidence retained in `build/log4j-probe-20261226-130456/`.

Reproduce: `build-log4j-compat.ps1`, `test-log4j-compat.ps1`; `test-world-save.ps1 -Log4j -DisableOptimizations` and `-Log4j -Candidate GsonJna` with/without `-Legacy`; `dist/legacycore-launcher.exe --smoke --gson --jna --log4j`. Full compatibility/release suite and legitimate authenticated gameplay remain outstanding.
