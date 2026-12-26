# LegacyCore 0.3.0 (development preview)

An independent experimental mod loader and performance framework for Minecraft Java Edition 1.8.9, built without Forge, Fabric, Mixin, or LaunchWrapper.

LegacyCore does not contain Minecraft or its assets. This development preview includes experimental client-only optimizations and diagnostics; it does not yet claim a measured FPS improvement.

## What's new

- API v2: synchronous typed event subscriptions and unsubscribe handles.
- Version-specific client tick and frame hooks. The Minecraft 1.8.9 obfuscated client class is `ave`; its tick and game-loop methods are `s()V` and `av()V`. These map to `func_71407_l` and `func_71411_J` respectively.
- Opt-in frame metrics mod reporting 240-frame windows: estimated FPS, mean frame interval, p95, p99, maximum interval, and tick count.
- A bundled ASM 9.7.1 bytecode library, with its BSD license included in the loader.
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
- `-Dlegacycore.profileChunks=true` - every two seconds, report completed client rebuild, transparency resort, display-list upload, VBO upload and dispatcher upload-drain calls, grouped by the client frame thread, other threads, or unclassified before the first frame. Includes counts, elapsed totals/means/maxima, and cumulative counts of calls taking at least 2, 8 and 16 ms. Upload-drain time includes nested uploads; other threads can overlap. Do not sum overlapping stages or interpret elapsed totals as GPU timings. Failed calls are not included. Scheduling, work contents, and render order are unchanged. Turn profiling off for final throughput comparisons. For diagnostic A/B runs, keep the same world, route, render distance and options; compare the native Use VBOs setting OFF and ON. LegacyCore does not change it automatically.

All optimization modules check vanilla class fingerprints and skip unknown variants. Local Java 8 tests verify real client class definitions, exact string-width parity on synthetic glyph tables, cache hits/invalidation/collisions, chunk wrapper installation, primitive FIFO order, and identical visibility matrices and visited cells across 140 deterministic chunk layouts. The genuine model class and its facing snapshot are JVM-verified. Actual interactive rendering, resource-pack parity and end-to-end performance still need measurement.

### Local visibility microbenchmark

On a Ryzen 5 5600 and the Prism legacy Java 8u51 runtime, three separate warmed JVM pairs ran 600 measured visibility computations each on a deterministic 163 chunk with a solid central wall. Median elapsed time changed from 113.8 to 65.2 microseconds per computation (about 43% less time). Thread allocation changed from 246,496 to 2,624 bytes per computation (about 98.9% less). This measures an isolated client visibility computation including test setup, not whole chunk rebuilds, FPS, GPU time or game joining. All checksums matched; timing varies by workload and runtime. Reproduce using the local-only VisibilityProbe and the optional JVM property `-Dlegacycore.benchmarkVisibility=true` on both the unmodified and agent-enabled runs.

## Getting started (Prism Launcher)

Build the project (see below), then:

1. Create a separate vanilla Minecraft 1.8.9 instance and launch it once.
2. Select a current Java 8 runtime in the instance's Java settings.
3. Enable instance-specific Java arguments and append the following argument without replacing the other JVM options:

   ```text
   -javaagent:C:\path\to\dist\legacycore-loader-0.3.0.jar
   ```

   If needed, append `=C:\path\to\game-directory` to explicitly select the working directory. Quote the entire argument if the path contains spaces. Replace any old LegacyCore agent argument if upgrading; never use both agents at once.
4. Launch and check the console for `LegacyCore 0.3.0 AGENT READY` and `Installed client tick and frame hooks in ave`.
5. Add `dist/frame-metrics.jar` to the instance's `legacycore-mods/` directory and restart. You can keep `hello-mod.jar` in the same directory.
6. Enter a world and look for `Frame window: 240 intervals ...`. Remove the metrics JAR to disable sampling, or remove the agent argument to return to vanilla.

Modrinth App 0.24.0 rejects custom `-javaagent` arguments (see [modrinth/code#8584](https://github.com/modrinth/code/issues/8584)). Prism is the recommended launcher. The alternative official-launcher profile installer is experimental and unverified end to end.

## Build and tests

Use JDK 21 (or a JDK supporting `javac --release 8`) on Windows:

```powershell
.\build.ps1 -JavaHome 'C:\path\to\jdk-21' -Java8Home 'C:\path\to\java8'
```

If only a newer JRE and Java 8 runtime are available, use the Eclipse compiler fallback:

```powershell
.\build.ps1 -JavaHome 'C:\path\to\jre-21' -Java8Home 'C:\path\to\java8' -UseEcj
```

The build downloads pinned, SHA-256-verified ASM and (for the fallback) ECJ from Maven Central. It compiles Java 8 bytecode and runs the synthetic bootstrap and agent tests. The optional Java 8 runtime additionally tests the agent under Java 8.

For an optional local-only verification against an installed Minecraft 1.8.9 client, pass `-PrismLibraries 'C:\path\to\PrismLauncher\libraries'` together with `-Java8Home`. The verification defines the genuine client class without starting the game or authenticating. No client files are included in build outputs.

Output files:

- `dist/legacycore-loader-0.3.0.jar`
- `dist/hello-mod.jar`
- `dist/frame-metrics.jar`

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
- The genuine obfuscated Minecraft 1.8.9 client class has been transformed and defined with the Java 8 verifier enabled without running the client.
- The initial 0.3.0 GC preview was smoke-tested in singleplayer and on one multiplayer server. A small non-controlled comparison suggested less GC activity but did not establish reduced maximum loading stalls. The new rendering modules still require interactive and controlled A/B testing.

Only install trusted JARs. Mods execute with your user privileges. The prototype shares a classpath among mods, has no mod sandbox or complete remapping layer, and does not isolate ASM from other versions. It does not replace the game or its authentication.

## Roadmap

1. Confirm real client events and diagnostics against a fixed gameplay scenario.
2. Establish baseline frame-time and memory measurements.
3. Add narrowly scoped and reversible performance patches with A/B tests.
4. Extend mappings and conflict detection.
5. Investigate LWJGL 3 and modern Java compatibility after the core is stable.

The `main` branch remains the 0.1.1 baseline while development continues on `develop`.

## Third-party software

ASM 9.7.1 is included in the loader under its BSD-3-Clause license. See [third-party/ASM-LICENSE.txt](third-party/ASM-LICENSE.txt). Eclipse ECJ is an optional build-only tool and is not included in the loader. No project-wide license has been selected yet.



