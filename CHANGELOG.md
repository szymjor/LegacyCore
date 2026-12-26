# Changelog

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


