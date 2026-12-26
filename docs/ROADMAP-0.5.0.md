# LegacyCore 0.5.0 roadmap - resource efficiency and client stability

## Scope

Use the verified 0.4.0 LWJGL 3-only baseline and Java 25. Prioritize memory lifetime, frame-time consistency, and rendering correctness. All changes must be client-side, independently reversible, and justified by an observed problem or a measured hotspot. Do not modify packet processing, gameplay, authentication, reach, tick scheduling, anti-cheat behavior, or original online dependencies. Mojang decision-dependent sign-in and authenticated multiplayer verification are deferred, not waived for release.

## Milestones in implementation order

| ID | Priority | Work item | Acceptance criteria |
| --- | --- | --- | --- |
| 05-01 | P0 | Controlled baseline (LC-05, LC-13) | Fixed copied world/settings, same path and warmup, at least three matched runs; record p50/p95/p99 frame times, hitches, heap/GC, client chunk cost. No global FPS promise. |
| 05-02 | P0 | World lifecycle and map cleanup (LC-07) | Repeat existing map probe, world joins/leaves and dimension changes; verify no retired map entries, stale textures, save regressions or GL errors. Keep independent switch. |
| 05-03 | P1 | Texture registry and banner cache lifecycle (LC-08, LC-09) | Reproduce retained objects first; retire only verified expired resources after original deletion, preserve unrelated textures and exact appearance. |
| 05-04 | P1 | Reuse texture upload buffers (LC-18) | Measure allocation and upload cost, avoid stale bytes and cross-thread ownership, verify atlas/mipmap/texture output by readback. |
| 05-05 | P1 | Resource pack archive/stream lifecycle (LC-10, LC-12) | Repeated local pack changes, exact textures/icons, Windows rename/delete succeeds after unload; no resource-pack network protocol or download policy changes. |
| 05-06 | P1 | Render/model allocation reduction (LC-17, LC-20) | Measure hot paths, cache only verified immutable data with reload invalidation; exact geometry and texture output. |
| 05-07 | P1 | Remove redundant GL state operations (LC-19, LC-32) | Prove redundant state transitions and preserve blend, depth, shading, transparency, UI and held-item rendering. |
| 05-08 | P1 | VBO and chunk rendering resource lifecycle (LC-30, LC-13) | Test repeated local chunk transitions and reloads, correct buffer ownership and release; no chunk scheduling, visibility delay or network timing alterations. |
| 05-09 | P2 | Font/UI rendering and particle allocation (LC-15, LC-16, LC-21) | Implement only measured hotspots; exact text/formatting and particle order/count/lifetime; no visual shortcuts. |
| 05-10 | P2 | Stability and resource reload regression (LC-27-29, LC-35) | Target reproduced local issues in language/settings reload, malformed local assets, audio device lifecycle, fullscreen/resize and repeated clean exit. Keep valid behavior unchanged. |
| 05-11 | P0 | Loader/launcher validation and regression | Build and test Java/Rust, all eight candidate classpaths, static 3,904-class protocol scope, graphics/audio/input probes, copied world save tests with switches off/on, controlled performance reruns; retain failures, baseline and hashes. |

P2 is conditional: skip any item that is not reproduced or produces no measurable improvement. Milestone numbers are work order, not claims that a defect exists. New optional fixes default off and require exact fingerprint/negative checks. Existing 0.4.0 local shutdown guard remains enabled in the normal launcher. Keep the 0.4.0 archived rollback available, but only LWJGL 3 in normal launches.

## Explicitly out of scope until later

- Microsoft/Mojang approval-dependent sign-in and full authenticated multiplayer. Resume after an approval decision; verify legitimate ownership and actual gameplay before public release.
- Guava, Netty and Authlib replacement; network/resource-pack protocol changes, simulation/tick/movement/combat adjustments. Keep pinned original online libraries and current experimental local-only candidates.
- New chunk-renderer architecture, adaptive mesh scheduling (LC-14), aggressive culling/terrain batching (LC-24-26), and skin download-worker changes (LC-11). These have higher correctness or multiplayer risk; require a separate reviewed milestone. No new graphics backend.

## Completion definition

Every completed fix has a local reproduction or profile, targeted regression results and rollback switch; no protected protocol or auth class changes, no unexpected rendering differences or world-save failures. Record measured gains with test conditions, regressions and limitations. Run full release compatibility/security checks only before release and after changes that warrant them; no public release until approval and authenticated gameplay requirements are met.