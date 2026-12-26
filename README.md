# LegacyCore 0.5.0 (development baseline)

An independent experimental mod loader and performance framework for Minecraft Java Edition 1.8.9, built without Forge, Fabric, Mixin, or LaunchWrapper.

LegacyCore does not contain Minecraft or its assets. This development preview includes experimental client-only optimizations and diagnostics; it does not yet claim a measured FPS improvement.

## 0.5.0 development scope

Start from the verified LWJGL 3-only 0.4.0 baseline. Focus on measured client rendering/resource-lifetime improvements and stability. Authentication and authenticated multiplayer verification are deferred until the Mojang application decision; they remain mandatory before public release. The original dependency/protocol boundary is unchanged.

This development tree has its own source, distribution, tests and local instance. It reuses the pinned tools/runtime cache in the sibling `LegacyCore-0.4.0/` rather than duplicating it. Previous worlds and private application settings are not migrated automatically. Historical reports in `docs/` refer to evidence under `LegacyCore-0.4.0/build/`. Use `cache-root.ps1` to resolve the shared development cache. For a fresh GitHub checkout, clone the `version/0.4.0` branch into the sibling `LegacyCore-0.4.0` folder, prepare its pinned local cache using your own authorized Minecraft installation, then build 0.5.0. No game files, credentials, or compiled distributions are included.

## Inherited from 0.4.0

- Java 25 LTS (Temurin 25.0.5.1+2), compiling the loader and bundled mods with Java 25 bytecode.
- ASM 9.11.1 with a pinned SHA-256; the Java 8 compiler fallback is removed.
- Native Rust launcher for Windows, using an isolated local instance and importing the existing game cache without depending on Prism at runtime.
- LWJGL 3.4.3 is the only backend in the current Windows launcher. Original LWJGL 2.9.4 artifacts are retained strictly for archived rollback and regression tests. The modern backend initializes GLFW, OpenGL and OpenAL and renders an isolated test world.
- Java 8 is no longer supported by the 0.4.0 loader. Keep 0.3.0 for the previous runtime.

## Existing loader features

- API v2: synchronous typed event subscriptions and unsubscribe handles.
- Version-specific client tick and frame hooks. The Minecraft 1.8.9 obfuscated client class is `ave`; its tick and game-loop methods are `s()V` and `av()V`. These map to `func_71407_l` and `func_71411_J` respectively.
- Opt-in frame metrics mod reporting 240-frame windows: estimated FPS, mean frame interval, p95, p99, maximum interval, and tick count.
- A bundled ASM 9.11.1 bytecode library, with its BSD license included in the loader.
- API v1 mod metadata remains accepted, including the 0.1.1 example mod.

## Experimental world transition optimization

Add the JVM argument `-Dlegacycore.skipWorldTransitionGc=true` to opt in. This removes exactly one explicit garbage collection request in the verified vanilla 1.8.9 client world-transition method. The normal JVM collector and other explicit GC calls remain unchanged. The patch checks the original client class SHA-256 and skips unknown variants. Set the argument to false to restore the original behavior (including when the optimization bundle is enabled). It does not modify networking or simulation code.

Frame metrics now report hitch counts, used Java heap and GC count/time deltas (`-1` means unavailable). The first GC window can include startup work, and GC time is aggregate JVM collection time, not measured frame stall duration. Compare repeated joins/leaves, heap usage and frame-time tails with the flag off and on. No gameplay or multiplayer performance benefit is established yet.

## Experimental rendering modules (additional 0.3.0 development build)

The following features are disabled by default. Enable the experimental combined optimization bundle with one JVM argument:

```text
-Dlegacycore.clientOptimizations=true
```

This enables four independent optimizations: world transition GC suppression, font width caching, the chunk visibility queue, and model facing caching. Explicit individual settings override the bundle (including `=false`). Diagnostics remain separately opt-in.

- `-Dlegacycore.chunkVisibilityQueue=true` - replace the linked, boxed FIFO used by the vanilla client chunk visibility flood fill with a bounded primitive FIFO. Reuse an internal read-only snapshot of facing directions during that traversal. The visit order, boundary checks, visited cells and visibility results remain unchanged.
- `-Dlegacycore.renderFacingCache=true` - avoid cloning the facing enum array at ten verified read-only sites in the block model renderer (including per-face bounds computations). The private snapshot preserves enum order and is never returned or mutated by the patched methods.

- `-Dlegacycore.fontWidthCache=true` - bounded cache of exact vanilla string widths (1024 direct-mapped slots per calling thread, one renderer at a time; strings 8-128 characters). It preserves formatting and Unicode width results by calling the original implementation on misses. Resource reload and Unicode/bidi setting changes invalidate the cache. Subclass instances bypass it. Test repeated HUD/chat text, resource reloads and language settings before claiming a benefit.
- `-Dlegacycore.releaseMapTextures=true` - independent, default-off map texture registry cleanup, not part of the general client optimization bundle. After vanilla deletes a retired map texture from OpenGL, remove its exact verified dynamic-map registry entry so obsolete 128�128 pixel arrays can be collected. The original deletion and renderer cache clear are unchanged. Does not change map updates, game semantics, packets or other texture types; counter metadata remains intact. See `docs/MAP-TEXTURE-VERIFICATION.md`.

- `-Dlegacycore.profileChunks=true` - every two seconds, report completed client rebuild, transparency resort, display-list upload, VBO upload and dispatcher upload-drain calls, grouped by the client frame thread, other threads, or unclassified before the first frame. Includes counts, elapsed totals/means/maxima, and cumulative counts of calls taking at least 2, 8 and 16 ms. Upload-drain time includes nested uploads; other threads can overlap. Do not sum overlapping stages or interpret elapsed totals as GPU timings. Failed calls are not included. Scheduling, work contents, and render order are unchanged. Turn profiling off for final throughput comparisons. For diagnostic A/B runs, keep the same world, route, render distance and options; compare the native Use VBOs setting OFF and ON. LegacyCore does not change it automatically.

All optimization modules check vanilla class fingerprints and skip unknown variants. Local Java 8 tests verify real client class definitions, exact string-width parity on synthetic glyph tables, cache hits/invalidation/collisions, chunk wrapper installation, primitive FIFO order, and identical visibility matrices and visited cells across 140 deterministic chunk layouts. The genuine model class and its facing snapshot are JVM-verified. Actual interactive rendering, resource-pack parity and end-to-end performance still need measurement.

### Local visibility microbenchmark

On a Ryzen 5 5600 and the Prism legacy Java 8u51 runtime, three separate warmed JVM pairs ran 600 measured visibility computations each on a deterministic 163 chunk with a solid central wall. Median elapsed time changed from 113.8 to 65.2 microseconds per computation (about 43% less time). Thread allocation changed from 246,496 to 2,624 bytes per computation (about 98.9% less). This measures an isolated client visibility computation including test setup, not whole chunk rebuilds, FPS, GPU time or game joining. All checksums matched; timing varies by workload and runtime. Reproduce using the local-only VisibilityProbe and the optional JVM property `-Dlegacycore.benchmarkVisibility=true` on both the unmodified and agent-enabled runs.

## Getting started (LegacyCore Launcher)

1. Use the existing pinned JDK and LWJGL cache resolved by `cache-root.ps1`; see the portable build instructions.
2. Build the loader using `build.ps1` and the compatibility agent using `build-compat.ps1`. Build the Rust launcher using Cargo from `launcher/`; copy the executable to `dist/legacycore-launcher.exe`.
3. Run `dist/legacycore-launcher.exe` without arguments. The launcher imports the required libraries and assets from a local Minecraft 1.8.9 cache into `runtime/` (Prism is only a possible source for existing files). It uses the separate 0.5.0 `instance/` folder and does not change the previous version's worlds or original game installation.
4. Select memory and optional optimizations. Extra Java 25 arguments are read from `jvm-args.txt` and validated before launch. Play locally and inspect `instance/launcher-logs/`. Each completed session records its backend and process exit status in `<timestamp>.exit.txt`; fatal JVM failures are directed to `<timestamp>.hs_err_pid<pid>.log` when HotSpot can generate a report.

This preview supports Microsoft OAuth and verifies Minecraft Java entitlements and profiles. The newly registered application still requires Minecraft Services approval before authenticated multiplayer can be tested. The local development test mode is not a public-release authentication solution. The current launcher uses only LWJGL 3 and enables the narrow integrated-server shutdown guard. The original LAN shutdown issue reproduced on both graphics backends, and the guard passed the local regression matrix; back up valuable worlds and use the official authenticated launcher for Internet multiplayer until authenticated verification is complete. No credentials or game assets are bundled in releases.

### Experimental dependency selection (local tests only)

Gson 2.15.0, JNA / JNA-platform 5.19.1 and Log4j 2.26.1 can be selected independently in the launcher. All are off by default. Candidates are loaded only from `tools/dependency-candidates/` after verification against the embedded SHA-256 manifest; the original versions remain in `runtime/libraries/`. Each selection has its own `instance-candidates-<selection>` directory, without modifying the normal instance or its worlds. Uncheck all options to return to the original libraries and instance. The online launcher refuses candidate selections before sign-in. These are isolated compatibility experiments, not production upgrades. Log4j is supported by a separate local-only agent (`build-log4j-compat.ps1`) that restores one removed PatternLayout overload on the exact pinned candidate. The original game and Authlib classes are unchanged. The original logging configuration still uses deprecated plugin package scanning; modern Log4j reports warnings during startup.

CLI example: `dist/legacycore-launcher.exe --smoke --gson --jna --log4j` (also supported with `--prepare` or `--play`). The flags can be used separately. `--prepare` checks the hashes without starting a game. `fetch-dependency-candidates.ps1` prepares the pinned candidate cache if it is absent.

## Build and verification

```powershell
.\install-jdk.ps1
.\build.ps1 -PrismLibraries "$env:APPDATA\PrismLauncher\libraries"
.\test-lwjgl3.ps1
.\build-compat.ps1
.\test-compat.ps1
.\test-world-save.ps1
```

The loader uses the pinned ASM library and standard `javac --release 25`. Local client verification runs the original and transformed class tests on Java 25, without starting Minecraft. The standalone LWJGL 3 test checks native graphics and audio. The compatibility tests audit the client API calls and check input adapter semantics. The Rust launcher `--smoke` launches the actual game with LWJGL 3. Historical backend comparison remains available via the test scripts.

Build the Windows Rust launcher with Rust stable, using the GNU or MSVC Windows toolchain:

```powershell
cd launcher
cargo build --release --locked
cargo test --locked
Copy-Item target/release/legacycore-launcher.exe ../dist/
```

Launcher command-line tests: `--prepare` (import/validate local cache), `--import-smoke` (fresh import and restart without the source cache), `--smoke` (LWJGL 3 offline game startup and 240-frame window), `--validate-jvm` (validate configured JVM options), `--ui-smoke` (create and destroy the native window), `--play` (local game). The default mode opens the native GUI. The Java agent can also be used manually with a Java 25 runtime and the JVM flags documented in `docs/MODERN_RUNTIME.md`.
## Mod API

Compile a mod against the loader and implement `dev.legacycore.api.Mod`. Add a `legacycore.properties` file at the root of your mod JAR:

```properties
id=example
version=0.1.0
api=2
entrypoint=example.MyMod
depends=
```

During `initialize`, register event listeners and class transformers.

```java
context.events().subscribe(ClientTickEvent.class, event -> {
    // Client tick start.
});
context.events().subscribe(FrameEvent.class, event -> {
    double frameTimeMs = event.intervalMillis();
});
```

Events run synchronously on the client thread; keep handlers short. A listener throwing a RuntimeException is logged and unsubscribed, while fatal errors are not suppressed. Close the returned Subscription to unsubscribe explicitly. The frame event measures the interval from one game-loop start to the next, including frame pacing and stalls, not GPU render time.

## Verification and limitations

- Synthetic bootstrap and agent tests cover actual bytecode injection, dependency ordering, argument forwarding, event delivery, listener isolation, and unsubscribe.
- Tests verify the frame metrics window, API v1/v2 metadata compatibility, and rejection of missing, cyclic, or duplicate dependencies.
- The genuine obfuscated Minecraft 1.8.9 client class has been transformed and defined with Java 25 verification enabled without running the client.
- The initial 0.3.0 GC preview was smoke-tested in singleplayer and on one multiplayer server. A small non-controlled comparison suggested less GC activity but did not establish reduced maximum loading stalls. The new rendering modules still require interactive and controlled A/B testing.

Only install trusted JARs. Mods execute with your user privileges. The prototype shares a classpath among mods, has no mod sandbox or complete remapping layer, and does not isolate ASM from other versions. It does not replace the game or its authentication.

## Roadmap

1. Confirm real client events and diagnostics against a fixed gameplay scenario.
2. Establish baseline frame-time and memory measurements.
3. Add narrowly scoped and reversible performance patches with A/B tests.
4. Extend mappings and conflict detection.
5. Validate LWJGL 3 visual/input parity, measure latency under controlled conditions and implement official account authentication.

This workspace preserves 0.3.0 and the completed 0.4.0 development baseline separately from the active 0.5.0 project.

## Third-party software

ASM 9.11.1 is included in the loader under its BSD-3-Clause license. See [third-party/ASM-LICENSE.txt](third-party/ASM-LICENSE.txt). No project-wide license has been selected yet.







### World-save regression

Run `test-world-save.ps1` from the project root to create a disposable world in `build/`, invoke the actual Save and Quit menu action, render the main menu, and verify a freshly written level.dat and process exit code 0. The optional `-CopyCurrentWorld` switch uses a disposable copy of the local test instance's New World and settings; the original save is not modified. `-DisableOptimizations` tests the compatibility backend without the optional optimization bundle. `-Legacy` selects LWJGL 2 for comparison. `-Lan` briefly opens the disposable world to the local network to exercise LAN disconnect behavior; use only on a trusted network. This test mod is not distributed with the production instance.


### Full migration revalidation

See [docs/VERIFICATION-0.4.0-FULL.md](docs/VERIFICATION-0.4.0-FULL.md) for controlled frame interval results, legacy optimization microbenchmarks, repeated save/exit tests and the independent dependency compatibility screen. See [LWJGL 3-only verification](docs/LWJGL3-ONLY-VERIFICATION.md) for the integrated-server shutdown repair, modern-only launcher checks and remaining limitations. The local test scripts do not touch the running instance's save.

## Multiplayer compatibility

Run test-online-compat.ps1 to check transformer scope against actual vanilla client and networking bytes, or add -Server <hostname> to compare the vanilla protocol 47 status pinger across five configurations. See [multiplayer verification](docs/MULTIPLAYER-COMPATIBILITY.md) and [development rules](AGENTS.md). Status tests do not establish authenticated gameplay compatibility.

