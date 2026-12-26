# LegacyCore 0.4.0 autonomous verification - December 26, 2026

## Controlled performance measurements

Hardware: AMD Ryzen 5 5600, Radeon RX 6600. Minecraft 1.8.9, same disposable snapshot of the local test world, 960 � 540 window, 12-chunk render distance, fancy graphics, VBO on, VSync off. Camera and position were checked in the saved NBT after every run and matched the snapshot. No LAN or movement in the performance scenario. Each process warmed for 4 seconds after world load, then captured raw frame-start intervals for 7 seconds. Three independent processes per uncapped configuration, alternating order; one additional capped run per optimized Java 25 backend. Heap limits were 512 MiB/4096 MiB. Java 8 uses the previous 0.3.0 loader; Java 25 uses 0.4.0. Default JVM GC ergonomics were not made equal across major Java versions.

| Configuration | Optimization bundle | Runs | FPS | P95 ms | P99 ms | 1% low FPS | Max ms |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Java 8u51 / LWJGL 2 | off | 3 | 707.58 | 2.05 | 2.56 | 243.32 | 39.88 |
| Java 25 / LWJGL 2 | off | 3 | 769.63 | 1.97 | 2.43 | 307.79 | 9.87 |
| Java 25 / LWJGL 2 | on | 3 | 768.49 | 1.94 | 2.44 | 303.65 | 15.40 |
| Java 25 / LWJGL 3 | off | 3 | 753.19 | 2.05 | 2.54 | 281.47 | 38.13 |
| Java 25 / LWJGL 3 | on | 3 | 745.96 | 2.11 | 2.53 | 291.87 | 21.41 |
| Java 25 / LWJGL 2, 120 cap | on | 1 | 119.99 | 9.28 | 9.52 | 104.86 | 9.60 |
| Java 25 / LWJGL 3, 120 cap | on | 1 | 120.00 | 8.33 | 8.34 | 115.45 | 11.25 |

FPS is frame count / captured duration; P95/P99 are pooled raw interval percentiles, not averages of windows. 1% low FPS is the reciprocal of the average duration of the slowest 1% of intervals. Java 25 increased LWJGL 2 throughput by 8.77% in this scene. The LWJGL 3 throughput difference versus LWJGL 2 with optimizations disabled was -2.14%; at 120 FPS the LWJGL 3 P99 was 12.39% shorter. The stationary scenario does not stress chunk generation, camera motion, networking or physical input latency. The capped run is a single sample per backend. No universal FPS claim or proof of unchanged input-to-photon latency follows.

All 17 benchmark runs completed Save and Quit, wrote updated level.dat, rendered the main menu and exited normally. Raw data and run logs: build/benchmark-20261226-035254/ (local, ignored by Git). Reproduce with benchmark-matrix.ps1 and summarize-benchmark.ps1. The Java 8 baseline is for isolated historical testing only.

## Old client optimization checks

- Actual vanilla/transformed 140-layout visibility parity passed; independently checked visited cells and model-facing snapshots. Three warmed wall-layout microbenchmark pairs: 92.1/95.7/96.1 us per original computation vs 70.8/72.3/70.7 us optimized; 246,496 vs 2,624 bytes allocated per operation. Median time difference -26.0%, allocation difference -98.94%. Keep chunk visibility queue as a proven local optimization, still opt-in pending dynamic-scene testing.
- Exact font-width parity, collision, renderer isolation, and invalidation tests passed. Repeated-label microbenchmark median 126.2 ns plain vs 7.2 ns cached; high-cardinality workload median 190.3 ns plain vs 210.3 ns cached. Useful for repeated UI labels but not universal; keep independently configurable.
- Explicit world-transition GC removal remains exact-fingerprint gated and the bytecode test confirmed only the intended call is removed. No isolated transition-latency win established; keep optional, not a crash fix.
- Read-only render facing snapshot and chunk profiler passed correctness tests. The profiler measures, not optimizes. The all-on bundle showed no FPS gain in the stationary scene; don't default-enable it on that basis.
- Native graphics readback, OpenAL, 400 API references, input event/delta order, deadline invariant, three compatibility window resize/destroy/create and audio lifecycle cycles passed on Java 25.
- Previous intermittent LWJGL 3 LAN world-exit regression remains unresolved. Test batch build/stability-20261226-035905/ passed 7/7 cases: LWJGL 3 with GL diagnostics, normal LAN with bundle on/off, LWJGL 2 LAN, FFM LAN, modern Gson/JNA on LWJGL 3 LAN and LWJGL 2 offline. One OpenGL 1281 error occurred in the modern-candidate run, without crash; it has also occurred with original libraries. No causal link to the candidates is established. New GL debug flag and JVM fatal/exit reports remain available; the original save was never modified.

## Old dependencies

All 35 local game library JARs matched cached Prism component SHA-1 metadata; a SHA-256 lock manifest was generated and is checked by the Rust launcher. 24 native DLL comparisons matched their verified archives, now also checked on reuse. Local fixed Log4j core JndiLookup lookup implementation returned null in the bytecode; this is evidence of that targeted mitigation, not a general security audit.

Candidate artifacts were fetched from Maven Central, checked against published checksums, and pinned in docs/DEPENDENCY-CANDIDATES-SHA256.txt. Production library selection is unchanged pending broader compatibility testing. Static screen counts refer to direct class and member references in the original game and remaining dependencies, not runtime reflection, native ABI or protocol behavior.

| Candidate | Static screen | Local game result | Decision |
| --- | --- | --- | --- |
| Gson 2.15.0 | 19 types, 68 members, 0 missing | combined with JNA: LWJGL 2 offline and LWJGL 3 LAN passed | candidate for optional upgrade |
| JNA/JNA-platform 5.19.1 | 16 types, 40 members, 0 missing | combined with Gson: same passes | candidate for optional upgrade |
| Guava 33.8.0-jre | 56 types, 161 members, 10 missing | not substituted | needs compatibility work for removed checked futures, Objects helpers and callbacks |
| Log4j 2.26.1 | 12 types, 32 members, 1 missing | not substituted | Mojang QueueLogAppender calls a removed PatternLayout overload |
| Netty 4.2.22.Final | 60 types, 277 members, 33 unresolved (including Mojang's legacy Bootstrap override) | not substituted | separate networking/ABI migration required; no protocol changes |

References:
- https://www.minecraft.net/en-us/article/important-message--security-vulnerability-java-edition
- https://docs.oracle.com/en/java/javase/25/migrate/migrating-jdk-8-later-jdk-releases.html
- https://netty.io/wiki/netty-4.2-migration-guide.html
- https://netty.io/news/2026/09/09/4-1-EOL-announcement.html
- https://github.com/google/gson/releases
- https://github.com/google/guava/releases

Reproduce: fetch-dependency-candidates.ps1, test-dependency-audit.ps1, test-world-save.ps1 -CopyCurrentWorld -Candidate GsonJna. These are isolated tests, not an offer of authenticated multiplayer support. Public-server correctness, resource-pack permutations, different GPUs, real physical input latency and the intermittent LAN issue require further validation.

## Optional FFM backend follow-up

LWJGL 3 + Java 25 with the optimization bundle and FFM memory backend: 3 uncapped repetitions (736.90 FPS, P95 2.009 ms, P99 2.522 ms, 1% low 277.31 FPS, maximum 40.203 ms), one 120 FPS-capped run (119.52 FPS, P95 8.334 ms, P99 8.336 ms, 1% low 80.74 FPS, max 33.76 ms). Four out of four additional Save and Quit tests passed. The previous LAN run also passed and emitted no LWJGL Unsafe warning. The FFM throughput result is approximately 1.21% lower than the default LWJGL 3 memory backend with optimizations enabled; FFM remains an option, not the default.

Across the 17 main benchmark runs, seven dedicated stability/candidate tests, and four FFM benchmark runs, all 28 saved worlds returned to the menu and exited normally. Four OpenGL error messages appeared across these runs, all on LWJGL 3 (two ordinary benchmark starts, one FFM start and one candidate-dependency LAN start). The earlier intermittent LAN crash was not reproduced during this batch, but the OpenGL regression is not resolved. Do not equate 28 passes with a stability guarantee. Default launcher choices and production dependency versions are preserved.
