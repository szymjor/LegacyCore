# Retired map texture registry cleanup (LC-07) - 2026-12-26

## Reproduced issue and scoped change

Inspection of the locally owned 1.8.9 bytecode found that the map renderer (`avq.a()V`) calls the original texture manager deletion (`bmj.c(jy)`) for each private map texture and then clears its own map cache. The texture manager deletes the OpenGL texture name but does not remove its registry entry. Each dynamic map texture holds a 128�128 int pixel array (65,536 bytes), causing retained heap allocations after the renderer releases maps. No claim is made that the GPU texture itself leaked: the probe verifies that vanilla and the candidate both delete the GPU names.

The optional transformer is fingerprint-gated to one call in `avq.a()V`. It preserves the original deletion, then removes only a `minecraft:dynamic/map/` registry entry with the exact vanilla dynamic texture type and a verified vanilla texture-manager resource fingerprint. Unknown manager types or fingerprints are skipped; the dynamic-name counters are intentionally retained. No shared simulation, texture update, input timing, networking, authentication, or resource-pack protocol changes. Independent `-Dlegacycore.releaseMapTextures=true` is default off, including when the existing optimization bundle is enabled; online launcher continues to ignore extra local JVM flags.

## Verification

- Reproduced original retention in a local world with actual vanilla map textures. Three successive 64-map batches retained 64, 128 and 192 map entries, respectively 4, 8 and 12 MiB of pixel-array payload alone. Initial probe had a test-only texture-binding restore reflection error after these measurements; corrected the test and retained original failure evidence. The corrected baseline-off probe passed on both LWJGL 2 and 3, reproducing the same retention and completing save, menu and exit checks.
- Candidate: both LWJGL 2 and 3 passed three identical 64-map cleanup cycles with 0 retired map entries and 0 retained pixel-array bytes; recreated a previously used map, preserved unrelated dynamic texture and verified original GPU deletion. Both isolated worlds saved, rendered main menu and exited normally (exit 0), no GL error markers or disabled listener errors.
- Static scope: 3904 classes audited, 1166 protected network/authentication classes unchanged; map option changes only `avq` besides existing client hooks (`ave`); baseline/off and bundle scope unchanged; unknown fingerprint rejected. No change to LWJGL compatibility adapter scope. Loader build and fixture suite passed.
- These are retained array payload counts, not measured process RSS, VRAM savings, FPS gains or full multiplayer validation. Retaining the dynamic identifier counters is intentional; a small amount of metadata can still persist. No public gameplay testing or library changes in this milestone.

## Reproduction and deployment

`build.ps1 -DistDirectory <staging-directory>` builds without replacing a running instance's JAR. `test-map-textures.ps1 -DistributionDirectory <staging-directory>` checks the candidate on both graphics backends; `-BaselineOnly` checks the same tests with the option disabled. `test-online-compat.ps1 -LoaderJar <staged-loader>` checks transformer boundaries. Use a disposable world only; the probe intentionally stress-creates maps. Normal builds do not package the probe mod.

A running Minecraft session locked the canonical loader JAR. The new verified loader was staged in `build/map-cleanup-staged-dist/` until the canonical JAR was confirmed unlocked. The exact tested JAR was then copied to `dist/legacycore-loader-0.4.0.jar` and its SHA-256 verified. This is a development preview, not a release. Do not copy over a locked JAR or terminate the user's game without permission. Prior verified distribution copies are in `build/reference-before-map-cleanup/`.

Evidence: `build/map-textures-world-20261226-133043/` (original initial measurements and test correction), `build/map-textures-world-20261226-133240/` (candidate), `build/map-textures-world-20261226-133340/` (corrected baseline-off on both backends), `build/online-compat-20261226-133416/protocol-audit.log`, `build/map-cleanup-staged-build.log`.
