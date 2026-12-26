# LWJGL 3-only launcher and integrated shutdown verification (2026-12-26)

## Shutdown defect and repair

The copied-world LAN regression reproduced without optional optimizations and with them. Original LWJGL 3: 2/4 successful saves; original LWJGL 2 control: 1/2. All three hangs had the same client `bpo.w` / Guava `Futures.getUnchecked` stack while the integrated server thread was absent. The local server's final logout task can remain queued after the worker terminates. This is not a graphics-specific failure.

The fingerprint-gated `IntegratedShutdownTransformer` adds one guard before the original wait in `bpo.w()V`. The helper verifies the exact vanilla superclass resource fingerprint and field types. It never imposes a timeout on a live server; it preserves completed, failed and cancelled futures and interrupt semantics. Only after the server worker has terminated, the stopped flag is true, and the exact still-incomplete task remains in its queue does the guard remove and cancel that task and substitute a completed null result. The original logout call, save calls, shutdown continuation and crash reporting remain in place. Unknown states are left unchanged. This is a local integrated-server lifecycle repair, not a change to remote server protocol or gameplay simulation.

- Deterministic thread/queue probe passed, including live task completion and interrupt preservation.
- 6/6 real copied-world LAN save/exit cases passed with the guard (4 LWJGL 3, 2 LWJGL 2, optimizations off/on); no GL or server exception markers.
- 2/2 additional LWJGL 3 real terminated-server queue probes passed, one with each optimization setting. In one run the actual vanilla logout task was retired before world unload; both injected test tasks were also retired after termination. All copies saved updated level.dat, rendered menu and exited 0.
- 3,904-class bytecode audit passed (1,166 protected classes unchanged, exactly one added call in `bpo.w` plus existing client hooks, negative fingerprint rejection); LWJGL adapter still touches only the original nine classes.
- Graphics/audio/input compatibility: 400/400 member references, synthetic input order/delta/pacing, three display/resize/input/OpenAL cycles, 9/9 bit-identical projection readbacks, GLFW pixel readback and OpenAL native probe passed.

## Modern-only launcher

The Rust launcher prepares only LWJGL 3.4.3, verifies the eight pinned jars, requires its compatibility agent, uses `runtime/natives-lwjgl3`, removes the backend checkbox and rejects all four historical `--legacy-*` launch commands. The integrated-server guard is enabled by the launcher (manual agent mode remains independent default-off with `-Dlegacycore.guardIntegratedShutdown=true`). Original online dependencies and local-only candidate isolation are intact.

- Rust 8/8 tests passed, including all eight actual candidate classpaths containing exactly the eight LWJGL 3 artifacts and no LWJGL 2 artifacts.
- GUI creation, cache preparation, Java preflight, actual 240-frame local startup and synthetic credential transport startup passed. The latter is not real sign-in or gameplay.
- Fresh import and cache-only repeat passed; verified no original LWJGL 2 jar directory or native directory was imported.
- Five vanilla status pings against the designated server passed (protocol 47), including the current LWJGL 3 guard-enabled configurations. No authenticated connection or gameplay occurred.
- Canonical `dist/legacycore-launcher.exe` and loader are the exact tested builds. Old launcher binaries and previous loader are retained at `build/reference-before-lwjgl3-only/`. Historical LWJGL 2 JARs/natives remain in the dependency cache for comparison only; they are not loaded in normal launches. The old external profile installation script is historical and not the modern-only Windows launcher.

Evidence: `build/lan-legacy-control-20261226-140934/`, `build/guarded-lan-20261226-141140/`, `build/guarded-real-queue-20261226-141426/`, `build/online-compat-20261226-142016/`, `build/lwjgl3-only-cargo-test-llvm-dlltool.log`, `build/lwjgl3-only-cargo-build.log`, `build/lwjgl3-only-compat.log`, `build/lwjgl3-only-native.log`, `build/lwjgl3-only-launcher-tests-20261226-141813/`.

Development preview only. Physical input latency, broad third-party mod compatibility and authenticated multiplayer gameplay remain unverified. A finite test matrix cannot certify the absence of all regressions. Back up valuable worlds. Microsoft/Mojang approval and authenticated end-to-end testing remain release gates. Do not equate protocol status or synthetic credential transport with authenticated gameplay.