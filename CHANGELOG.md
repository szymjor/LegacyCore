# Changelog

## 0.5.0 - Development baseline (unreleased)

- Branch from the tested 0.4.0 LWJGL 3-only development build; keep the prior version independently runnable.
- Reuse the pinned local developer/runtime dependency cache without copying previous game instances. version-specific build outputs are separate.
- Defer Microsoft/Mojang approval-dependent sign-in and authenticated multiplayer verification until the application decision, before release. Continue strictly client-side measured performance and stability work.

## 0.4.0 - Modern runtime and independent launcher preview

- Move the build and loader to Java 25 LTS; remove the Java 8/ECJ build fallback.
- Update ASM to 9.11.1 with a pinned SHA-256 and retain the original fingerprint-gated client optimizations.
- Add native Rust Windows launcher, separate local cache and game directory, offline launch, memory controls and game logs.
- Add reproducible Java 25 installation and standalone LWJGL 3.4.3 native graphics/audio smoke test.
- Add the experimental LWJGL 3.4.3 game compatibility agent, including GLFW display/input, OpenGL call adapters and OpenAL lifecycle. Keep LWJGL 2.9.4 as a separate fallback. Verify 400 local API member references and render 240 frames in a generated local world.
- Validate extra Java 25 JVM options before game launch. Preserve input polling at the display-update boundary and avoid an extra wait on missed frame deadlines. Physical input-to-photon performance has not been measured.
- Persist the game backend and process exit code in per-session launcher reports; direct JVM fatal error logs to the same launcher log directory.
- Add a dedicated Save and Quit regression probe, including world unload, menu rendering, updated save metadata and graceful game shutdown. A reported intermittent LWJGL 3 world-exit crash remains under investigation.
- Verify all cached game library artifacts against a SHA-256 lock manifest and verify native DLLs against their approved archives on reuse.
- Add controlled Java 8/25 and LWJGL 2/3 frame-interval benchmarks, an optional FFM comparison, actual save and lifecycle regression probes, and a separate modern dependency linkage screen.
- Add opt-in synchronous OpenGL driver error diagnostics (no extra work per frame by default).
- Fix the reproduced LWJGL 3 projection GL_INVALID_VALUE by matching legacy GLU perspective multiplication, including degenerate input. Nine actual OpenGL matrix readbacks match LWJGL 2 bit-for-bit; no game code or networking behavior changed. The prior intermittent LAN shutdown crash remains unproven.
- Implement Microsoft OAuth PKCE, Xbox/XSTS authentication and Java ownership/profile verification. Minecraft Services application approval and authenticated gameplay remain pending.
- Add strict transformer-scope and vanilla protocol 47 status regression tests; preserve original network dependencies. All five status configurations passed against the designated server.
- Add independent, checksum-pinned Gson 2.15.0 and JNA/JNA-platform 5.19.1 local-only candidate selections, separate test instances, original-library fallback and a pre-authentication online guard.
- Add optional local Log4j 2.26.1 with a fingerprint-gated PatternLayout ABI adapter; preserve original logging configuration and Authlib/Netty, and verify default, explicit, exception, queue and rolling log behavior.
- Add independent default-off retired map texture registry cleanup after the original GL deletion; preserve other textures and dynamic identifier counters.
- Reproduce the LAN shutdown wait race on both backends; add a fingerprint-gated integrated-server logout wait guard that retires only a stranded task after the server thread has terminated. Verify normal completion and the actual terminated-server queue.
- Make LWJGL 3.4.3 the only normal Windows launcher backend, remove legacy CLI and UI selection, keep original library/cache artifacts and old binaries as test/rollback references. Verify fresh imports, exact classpaths, and actual launcher startup.
- No changes to network payload, protocol, shared simulation or remote server behavior.

## 0.3.0 - Experimental stability preview

- Add an opt-in, fingerprint-gated client world-transition GC patch. Only one verified explicit GC call is omitted.
- Extend frame metrics with hitch counts, used heap and garbage collector activity.
- Add a local vanilla-client patch regression test.
- Add independent, opt-in font width caching and client chunk work diagnostics.
- Separate client-frame-thread and other-thread chunk timings; measure dispatcher upload-drain duration and slow-call thresholds without changing scheduling.
- Add a primitive FIFO and private facing snapshot for client chunk visibility traversal.
- Cache read-only facing enum arrays at ten verified block-model rendering sites.
- Add an opt-in client optimization bundle with independent per-module overrides.
- Verify visibility matrices and visited cells against the original client over 140 deterministic layouts.
- Verify actual font width parity and bytecode wrappers against the local vanilla client.
- No changes to gameplay, packet handling or integrated-server simulation. Runtime and multiplayer A/B testing remain pending.

## 0.2.0 - Development preview

- Added API v2 with a typed synchronous event bus.
- Added client tick-start and frame-start hooks for Minecraft 1.8.9.
- Added a frame interval diagnostics mod with FPS estimate and percentile statistics.
- Added ASM 9.7.1 with verified dependency downloads and license notice.
- Added synthetic event and genuine client class verification tests.
- Preserved API v1 mod metadata compatibility.
- Documented Prism Launcher setup, current limitations, and the optional compiler fallback.

No performance improvement is claimed until interactive A/B measurements are available.








