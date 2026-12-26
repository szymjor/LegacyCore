# 0.4.0 verification - 2026-12-26

| Check | Result |
| --- | --- |
| JDK 25.0.5.1 and ASM 9.11.1 build | PASS |
| Synthetic hooks, mod ordering, metrics, and invalid dependency rejection | PASS |
| Genuine 1.8.9 class verification, GC scope, font parity, chunk profiling | PASS |
| Original/transformed visibility digest (140 deterministic layouts) | PASS: both d14492299e14cc23ae8f57e36d2de113270c7f48506a2a67ef2b6e9c2f3d9ad6 |
| LWJGL 3.4.3 standalone GLFW/OpenGL pixel test on AMD Radeon RX 6600 | PASS |
| LWJGL 3.4.3 standalone OpenAL device/context test | PASS |
| Rust launcher path validation unit test | PASS |
| Rust release native window creation/destruction | PASS |
| Fresh independent local cache import, then preparation without source cache | PASS |
| Rust release offline game launch, 240 real frame intervals, test child shutdown | PASS |

Game startup currently uses LWJGL 2.9.4 and original game dependencies. It produced warnings about deprecated Unsafe calls; the actual LWJGL 3 integration remains pending. Offline frame sampling is a functional smoke test, not a performance benchmark. Authenticated multiplayer and Microsoft ownership/sign-in remain untested and unimplemented in the independent launcher.
