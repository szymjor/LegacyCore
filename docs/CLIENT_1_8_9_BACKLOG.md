# Minecraft 1.8.9 client optimization backlog

## Scope and evidence

LegacyCore targets the unmodified Minecraft Java Edition 1.8.9 client and ordinary protocol-47 multiplayer servers. This is a research-backed candidate backlog, not a claim that every historical bug is covered or that every candidate is present in the vanilla client. Community fixes often target Forge, OptiFine or other versions as well. Confirm each candidate against the actual 1.8.9 bytecode and a reproducible test before implementing it. External projects are research references, not source-code imports.

Status: proposed backlog. LC-05, LC-06, LC-13, LC-15 and LC-17 have initial experimental implementations in 0.3.0 (LC-17: primitive chunk visibility FIFO and cached read-only renderer facing arrays); controlled interactive validation remains pending. Priority is based on user-visible impact, client isolation, regression risk and testability, not on unmeasured FPS promises.

## P0 - Safety and boundaries

| ID | Candidate | Validation |
| --- | --- | --- |
| LC-01 | Audit logging security mitigations and supported Java 8 runtime configuration | Verify actual launch configuration and dependency versions; document supported launcher setup. |
| LC-02 | Restrict server-provided resource-pack file resolution to authorized resources | Reject unsafe paths; test valid packs and rejected input without accessing outside approved roots. |
| LC-03 | Enforce a reviewed client-only transformation allowlist | Reject unknown bytecode signatures; do not transform network, shared simulation or server classes. |
| LC-04 | Provide independent module switches and fail-open behavior for optional optimizations | Vanilla behavior remains available; failures are diagnosed without partial unsafe patches. |

## P1 - Frame pacing and resource lifecycle

| ID | Candidate | Validation |
| --- | --- | --- |
| LC-05 | Improve frame-time capture, percentiles and hitch diagnostics | Compare identical baseline runs; avoid per-frame allocation and noisy logs. |
| LC-06 | Investigate explicit garbage collection on client world transitions | Confirm call site, compare transition latency and retained heap over repeated joins/leaves; keep normal JVM GC. |
| LC-07 | Release obsolete map textures and world-scoped render caches | Repeated dimension/world transitions; no stale texture use or increasing native memory. |
| LC-08 | Remove orphaned texture objects and duplicated texture registrations | Verify render-thread ownership and bounded texture counts. |
| LC-09 | Audit banner texture history and cache lifetime | Repeated banner loading; preserve animated and custom appearances. |
| LC-10 | Close resource pack archives and streams reliably | Repeated pack changes, file deletion/renaming on Windows, descriptor counts. |
| LC-11 | Bound skin/texture download workers and clean obsolete references | Stress test slow or failed downloads; preserve valid skin appearance. |
| LC-12 | Reduce excessive resource-pack icon decode/upload cost | Test large icons; maintain appearance and normal resource pack selection. |
| LC-13 | Profile chunk rebuild, upload and render costs separately | Fixed world traversal, daytime, render distance and cold/warm runs; no chunk scheduling changes yet. |
| LC-14 | Bound pure-client mesh build/upload work adaptively | Only after LC-13; no lost updates, holes, delayed visible block changes or changed packet handling. |

## P2 - Conservative rendering efficiency

| ID | Candidate | Validation |
| --- | --- | --- |
| LC-15 | Bound font width caching | Verify exact results for formatting, Unicode, bidirectional text and resource reloads; invalidate on renderer state changes. |
| LC-16 | Batch compatible text rendering operations | Preserve glyph order, color, shadow, decorations and GL state. |
| LC-17 | Avoid unnecessary vertex and render-vector allocations | Pixel-equivalent rendering and allocation profiling. |
| LC-18 | Reuse safe texture-upload buffers | Verify atlas loads, render-thread access and no stale data. |
| LC-19 | Reduce duplicate render-state changes | Measure state transitions; preserve blending, depth, shading and alpha. |
| LC-20 | Avoid repeated immutable model and armor texture lookups | Invalidate at resource reload; preserve dynamic and custom rendering. |
| LC-21 | Remove expired particles efficiently | Preserve order, lifetime, count and appearance; do not disable effects. |
| LC-22 | Investigate duplicated or obsolete block-entity rendering | Preserve chest, sign, banner and other valid rendering; verify actual vanilla applicability. |
| LC-23 | Correct false-negative chunk frustum tests (e.g. MC-63020 and MC-70850) | Camera boundary test with no incorrectly missing terrain. |
| LC-24 | Explore conservative occlusion culling | Defer until correctness is proven; never conceal visible players, entities or relevant effects. |
| LC-25 | Explore batching terrain geometry and reducing draw calls | Preserve block updates, lighting, transparency sorting and texture-pack compatibility. |
| LC-26 | Modern chunk renderer backend | Separate experimental milestone; require visual parity and robust fallback. |

## P3 - Stability, visual correctness and menus

| ID | Candidate | Validation |
| --- | --- | --- |
| LC-27 | Avoid unnecessary full resource reloads after changing language | Verify translations, Unicode fonts, caches and resource packs. |
| LC-28 | Consolidate expensive settings refreshes (mipmap and sound sliders) | Preserve selected values, immediate feedback where needed and reload completion. |
| LC-29 | Harden handling of malformed textures, missing models and oversized atlases | Valid resources still load; report failures without modifying content. |
| LC-30 | Audit VBO deletion/upload lifecycle and buffer resizing | Stress chunk transitions, resource reload and display changes. |
| LC-31 | Handle invalid multiplayer-list icons and avoid temporary-buffer churn | Preserve server-list behavior and protocol. |
| LC-32 | Prevent renderer state leaks in transparent items and block entities | Visual comparison across transparent geometry, held items and GUIs. |
| LC-33 | Audit precision-related sky and animation jitter | Preserve world time and gameplay timing. |
| LC-34 | Audit settings persistence and locale-sensitive numeric parsing | Valid settings survive restart; test multiple locales. |
| LC-35 | Investigate audio resource lifetime and device stability | No changed sound cues, volumes or spatial information. |

## P4 - Separate experiments

- Compare modern supported Java 8 distributions using matching JVM options. Do not silently replace the user's launcher runtime.
- Research a newer LWJGL/OpenGL backend as an optional compatibility project, not a prerequisite for the existing loader.
- Investigate resource indexing and cache strategies only with measured memory and lookup improvements.
- Support mod interoperability separately from vanilla fixes. Forge-only issues and OptiFine-specific cape leaks are not vanilla fixes.

## Multiplayer exclusions

No changes to reach, collision or hit detection, movement, knockback, shared world/entity simulation, redstone, tick rate, client input timing, packet content/order/frequency, protocol, attack/use cooldown, visibility to gain information, or automation. Do not alter network or server logic to improve reported latency. Integrated-server optimizations are outside this client-only scope. Performance modifications are not a guarantee of acceptance by every server.

## Release gates

1. Reproduce the original issue on an unchanged 1.8.9 installation where possible; record evidence of vanilla applicability.
2. Implement one independently configurable change at a time, with exact class/method/signature matching, tests, and an English changelog.
3. Compare unmodified vanilla, instrumentation-only LegacyCore, and the candidate optimization. Keep runtime, JVM options, resolution, settings, world, camera path and background load constant.
4. Use repeated runs (at least three per configuration, ideally five), warmed and cold where applicable. Record mean FPS, pooled frame-time p95/p99, hitch counts above 16.7/33.3/50 ms, max frame time, heap/native resource use, and world-transition time. A 120 Hz capped run tests pacing separately from uncapped throughput.
5. Verify screenshots and interactive behavior, font reloads, custom resource packs, chunk updates, reconnects and world transitions.
6. Verify ordinary multiplayer connection and gameplay without network or simulation modifications. Do not claim universal server approval.
7. Reject regressions or inconclusive optimizations; retain a disable switch and clear rollback instructions.

## Proposed sequence

- 0.3.x: measurement quality and safety, first narrowly verified lifecycle fixes. Font caching may be a small independent experiment if profiling justifies it.
- 0.4.x: resource/texture lifetime and chunk work profiling.
- 0.5.x: targeted pure-client chunk scheduling, allocation and rendering fixes.
- Later: optional rendering architecture experiments, only after baseline correctness and compatibility.

Version grouping is provisional. No speedup is promised until a controlled comparison establishes it.

## Research references

- [PolyPatcher feature documentation](https://github.com/Chissl/PolyPatcher/blob/main/README.md)
- [Patcher](https://sk1er.club/mods/patcher)
- [Sarcio 1.8.9 feature documentation](https://github.com/QuicksilverMC/Sarcio/blob/main/FEATURES.md)
- [MemoryFix](https://github.com/prplz/MemoryFix)
- [Nothirium 1.8.9 port](https://modrinth.com/mod/nothirium-1.8.9-port)
- [Argentum](https://modrinth.com/project/argentum)
- [Resource Exploit Fix releases](https://github.com/Sk1erLLC/Resource-Exploit-Fix/releases)
- [Mojang security advisory](https://www.minecraft.net/ko-kr/article/important-message--security-vulnerability-java-edition)
- [Legacy LWJGL3](https://github.com/Zarzelcow/legacy-lwjgl3)
- [Hypixel allowed modifications](https://support.hypixel.net/hc/en-us/articles/6472550754962-Hypixel-Allowed-Modifications)

These references document existing approaches and reported issues; they do not prove that a particular fix is needed or suitable for LegacyCore.


## Java 25 and LWJGL 3 migration revalidation

| Area | Status after migration |
| --- | --- |
| Java 8-specific GC/JVM flags (LC-01, P4) | Retire old flags; verify Java 25 configuration. Audit logging dependencies separately. |
| LWJGL 2 native display, input and OpenAL internals | Backend-specific work may be obsolete on LWJGL 3, but remains relevant to the LWJGL 2 fallback. Validate actual behavior rather than carrying fixes over automatically. |
| World-transition GC (LC-06) | Rebenchmark under Java 25 with the patch independently disabled/enabled. Do not equate omission of explicit GC with a save-crash fix. |
| Font width, model facing, visibility queue and chunk work (LC-13, LC-15, LC-17) | Minecraft-side logic remains unchanged by the migration. Retain opt-in switches and run correctness and performance checks on both backends. |
| Texture, resource-pack and VBO lifecycle (LC-07 through LC-12, LC-18, LC-30) | Still pending client-level investigation; newer bindings do not manage Minecraft-owned resources automatically. |
| Other game renderer, GUI, settings and audio issues (LC-16, LC-19 through LC-29, LC-31 through LC-35) | Continue applicability review; do not assume an old report applies to the new backend. |
| Networking and logging dependencies | Local library manifest still contains Netty 4.0.23.Final, Guava 17.0, Gson 2.2.4, JNA 3.4.0 and fixed Log4j 2.0-beta9 artifacts. Audit compatibility and security before selectively updating; do not change multiplayer protocol behavior. |

Post-migration performance matrix: Java 25 + LWJGL 2/3, each with the optimization bundle off/on; compare to the prior Java runtime if available with identical client, save, settings, route and instrumentation. Separate uncapped throughput from 120 Hz pacing. Prioritize Save and Quit, LAN disconnect and repeated world transitions before performance acceptance.
