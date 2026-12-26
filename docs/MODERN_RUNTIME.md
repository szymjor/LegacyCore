# Java 25 and modern graphics runtime

## Backend selection

The Windows Rust launcher uses LWJGL 3.4.3 exclusively. It omits original LWJGL 2 JARs and natives from every normal import and launch, verifies SHA-256 for the eight modern artifacts, and requires the compatibility Java agent. Local and authenticated launch paths use the same Java 25 graphics backend. Historical libraries and native directories are retained for controlled comparison tests only; the old launcher executables are archived. The integrated-server shutdown guard is enabled by the launcher; manual agent startup retains an independent default-off property. See LWJGL3-ONLY-VERIFICATION.md.

## JVM options

`jvm-args.txt` is one argument per line. Comments begin with `#`. The launcher controls heap sizes, launcher agents and the classpath, and runs an actual Java 25 `-version` preflight using the configured extra options. Options which Java rejects or explicitly reports as ignored stop the launch with the error. This avoids silently masking unsupported legacy options. Examples checked on the actual Temurin 25.0.5.1 installation:

| Argument | Java 25 result |
| --- | --- |
| `-XX:+UseG1GC`, `-XX:+UseZGC` | Accepted individually |
| `-XX:+UseStringDeduplication`, `-XX:+AlwaysPreTouch` | Accepted (not a speed recommendation) |
| `-XX:+UseConcMarkSweepGC`, `-XX:+UseBiasedLocking` | Rejected |
| `-XX:PermSize=128m`, `-XX:MaxPermSize=256m`, `-XX:+UseFastAccessorMethods` | Rejected |
| `-XX:+ZGenerational` | Accepted by VM only as ignored/removed; launcher rejects it |

Default launcher flags are `--enable-native-access=ALL-UNNAMED`, `--add-opens=java.base/java.nio=ALL-UNNAMED`, controlled heap sizes, and the proper core/compatibility agent paths. No GC tuning is selected by default. Per-module `-Dlegacycore.*` flags remain usable except the main GUI-managed optimization toggle. An optional `-Dorg.lwjgl.system.memoryBackend=ffm` (LWJGL 3 only) was tested through actual game startup and 240 menu frames; it is not forced. Other old game libraries may still use deprecated or restricted APIs.

## Input and pacing

GLFW callbacks are processed once in the existing display update phase, not on a new timer or thread. Mouse events use a fixed primitive ring (no event object per move); legacy key codes and event order are retained. The framerate limiter does not add a full extra wait after a missed deadline. Tests cover synthetic key/character merging, repeat gating, focus release, mouse delta sign and consumption, and the missed-deadline invariant. These tests are not physical input-to-photon measurements; OS/driver processing, VSync, framerate caps, focus and GPU queues may alter total latency. Compare both backends with the same monitor, game settings, FPS/VSync and hardware measurement before claiming no regression.

## Compatibility code and licenses

`compat/src/main/java/org/lwjgl/util/vector/*` and `org/lwjgl/util/glu/GLU.java` are imported from the open-source Stein Bridge project, pinned at commit `5fcbed0bc021ca9781f7577464ad5d70f8bb2e08`, under MPL-2.0 with the upstream LWJGL2 BSD and Mesa GLU attribution. See `compat/licenses/`. LegacyCore's window, input, audio, call adapter and capability snapshot are independently implemented for this preview. No Minecraft JAR or assets are shipped. This is not a Stein distribution. LWJGL 3 modules are pinned to 3.4.3; see `LWJGL3-SHA256.txt`.

## Limitations

The actual game has started, initialized OpenGL 4.6 compatibility on AMD RX 6600, initialized OpenAL and rendered 240 frames in a generated local test world. Legacy Twitch streaming can fail when its separate historical SDK natives are absent; this is unrelated to normal rendering. Full visual equivalence, all controls, fullscreen transitions, resource packs, sound cues, compatibility of external mods, authenticated multiplayer, and input-to-photon latency remain unverified. Keep the archived rollback reference available; the normal launcher has no backend switch. No game simulation or network protocol changes are introduced by this compatibility agent.
