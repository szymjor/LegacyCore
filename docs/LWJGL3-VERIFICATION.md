# LWJGL 3 migration verification

- Java 25 local VM option checks: old CMS, biased locking, PermSize/MaxPermSize and UseFastAccessorMethods rejected; G1/ZGC accepted separately; ZGenerational reported as ignored.
- Direct client API audit: 400 distinct legacy member references resolved against LWJGL 3 and the compatibility module after mapped calls; missing 0.
- Keyboard and mouse callback/lifecycle synthetic probe, including no extra wait on a missed frame deadline.
- GLFW/OpenGL native smoke test on AMD Radeon RX 6600, OpenAL native initialization.
- Actual client menu: LWJGL 3.4.3 build 4, OpenGL 4.6 compatibility, textures and OpenAL, 240 real frame intervals.
- Optional FFM memory backend: real client startup and 240 menu frames.
- Actual generated isolated flat world: integrated server started, local player joined, 240 in-world frames observed (no user save or game assets distributed).
- Rust release: GUI smoke, JVM preflight, actual LWJGL 3 and LWJGL 2 menu startup passed.

These are functional checks, not comparative FPS or physical input latency benchmarks. See MODERN_RUNTIME.md for limitations.

## Save and Quit investigation

- Generated offline world (LWJGL 3, optimization bundle enabled): successful save, main menu and process exit 0.
- Disposable copy of the user's test world and settings (LWJGL 3, optimizations disabled): successful save, main menu and process exit 0.
- Disposable copy, LAN, optimizations enabled (LWJGL 3): one regression, logs stopped during integrated-server shutdown without reaching world-unload completion. A later repeat passed. Root cause not established; no compatibility fix claimed.
- Same LAN scenario on LWJGL 2 with optimization bundle enabled: passed.
- Launcher rebuilt with per-session exit status and JVM fatal-error file destination. The local-only regression mod also emits thread stacks after five seconds of blocked world unload.
- The earlier uncontrolled A/B runs suggested higher FPS with LWJGL 3 but differed in camera path and LAN state. Repeat controlled performance tests after the crash is resolved.
- Additional LAN run using the disposable copy (LWJGL 3, optimizations disabled): passed, including updated level.dat and process exit 0. No confirmed root cause.

## Projection GL_INVALID_VALUE regression (December 26, 2026)

A synchronous GL debug run reproduced five driver GL_INVALID_VALUE messages
during initial world rendering. The stack isolated all five to the LWJGL 3
GLU perspective facade: it used glFrustum, which requires positive clipping
planes and nondegenerate spans. The original LWJGL 2 GLU multiplies a perspective
matrix directly and handles the startup edge cases differently.

The new adapter computes the standard perspective matrix in single precision,
honors the original degenerate no-op semantics, and multiplies the current
matrix using a reusable per-thread direct float buffer. No Minecraft method,
network library, game logic or protocol was changed.

ProjectionProbe compares actual OpenGL readback on both backends with a
nonidentity input matrix in nine cases: standard projections, zero near,
zero far, equal planes, zero aspect, zero field of view and negative far.
Before the fix, the modern adapter emitted GL error 1281 in 6/9 cases and its
ordinary projection could differ in rounding. After the fix, all 9/9 matrices
and GL error values matched LWJGL 2 bit-for-bit on the RX 6600; zero errors.
Run test-projection.ps1 to reproduce (also included in test-compat.ps1).

The stricter post-fix bytecode audit still passes over 3,904 classes, with
all 1,166 protected status/transport/authlib/Netty classes unchanged.
This fixes the reproduced projection error, not necessarily every GL issue or
the earlier intermittent LAN shutdown failure. Do not equate absence of a
failure in a finite test batch with eliminating the original crash.

Four matched local LAN world-save runs before and four after the adapter change
(two with the client optimization bundle off and two on in each batch):
before 4/4 successful saves, five synchronous driver messages and one vanilla
GL 1281 report in one run; after 4/4 successful saves, zero driver error
messages and zero vanilla GL 1281 reports. All eight exited normally.
These are disposable world copies, not changes to the user's save.
Logs: build/gl-regression-20261226-045026/ and
build/gl-regression-fixed-20261226-045209/.

Full test-compat.ps1 after rebuilding: 400/400 member references resolved,
input order/delta/deadline probe PASS, three display/resize/input and OpenAL
lifecycle cycles PASS, all nine actual projection matrix comparisons PASS.
Physical input latency and authenticated multiplayer gameplay are not measured
by these tests. The LWJGL 3 backend remains experimental.

## LWJGL 3-only readiness (2026-12-26)

User goal: remove LWJGL 2 from the normal launcher/runtime after resolving documented regressions. Keep archived baseline and comparative tests; do not delete dependency caches or existing user data. The LAN save/quit race reproduced in disposable world copies with both optimization settings: 2/4 runs passed, 2/4 timed out (one optimization-off and one on). In both hanging cases the client waits in Futures.getUnchecked from bpo.w (source line 325) and the server thread is absent from the watchdog snapshot after the server logged world saving. Local bytecode confirms that bpo.w submits bpo$3 (player logout work) and waits indefinitely; MinecraftServer.a(Callable) checks the stopped flag before queuing the task. This strongly suggests a final-tick/queue shutdown race; it does not prove a graphics-backend-specific defect. No Netty/Guava/authentication or gameplay changes are approved. Do not mask the failure with an arbitrary timeout or force-kill. Verify the termination boundary and a matched LWJGL 2 control before a narrowly scoped integrated-server shutdown correction and repeat the save/quit matrix. Evidence: build/lwjgl3-only-readiness-20261226-133720/.
