# Multiplayer compatibility verification - 2026-12-26

## Historical report

This audit predates the final LWJGL 3-only launcher and integrated-server shutdown guard. See `LWJGL3-ONLY-VERIFICATION.md` for the newer regression evidence.

## Project invariant

LegacyCore targets rendering, audio, input and client-local performance. The
original Minecraft Java Edition 1.8.9 protocol (47), networking libraries,
authentication, and server-facing gameplay semantics are preserved. No Netty,
Authlib or packet changes were deployed in this audit.

## Static bytecode audit

Executed the actual core and LWJGL 3 transformers against the pinned local game
and relevant dependencies. 3,904 classes inspected, including 1,166 protected
status/transport/authlib/Netty classes and 979 classes with direct calls to
networking, crypto or session service APIs. The 1,166 protected classes were
byte-for-byte unchanged. Core optimizations OFF changed only the two event
hooks in the Minecraft client class (ave). ON changed ave, avn, bgf and bhw;
optional diagnostics added bho and bht. The graphics adapter changed exactly
nine classes, six graphics/client and three OpenAL classes. The audit compares
the complete method-invocation sequence against the expected LWJGL API mapping
and rejects unexpected transformation targets, including direct network/crypto
call classes. This is a scope and bytecode check, not a proof of all behavior.

## Live status test (user-designated server)

Actual vanilla 1.8.9 server-list pinger, Java 25. The pinger only uses STATUS
and never transmits credentials, login packets, chat or commands.

| Runtime | Loader | Fixes | Protocol | Result | Pong RTT |
| --- | --- | --- | --- | --- | --- |
| Java 25 / LWJGL 2 | none | none | 47 | PASS | 10 ms |
| Java 25 / LWJGL 2 | LegacyCore | off | 47 | PASS | 10 ms |
| Java 25 / LWJGL 2 | LegacyCore | on | 47 | PASS | 10 ms |
| Java 25 / LWJGL 3 | LegacyCore | off | 47 | PASS | 10 ms |
| Java 25 / LWJGL 3 | LegacyCore | on | 47 | PASS | 10 ms |

One sample per configuration; RTT is not physical input latency. The remote
server address is omitted from the public source snapshot. Local logs (not distributed)
are under build/online-compat-20261226-044800/.

User-reported separate gameplay test: local launcher log confirms LWJGL 3,
client hook installation without optional optimization patches, connection to
the designated server, receipt of 16 chat messages and normal process exit
(code 0). This was the user's own session, not a verified Microsoft-authenticated
join or an assistant-performed gameplay test. No server passwords or chat contents
are included in this report.

## Existing client performance and stability

See VERIFICATION-0.4.0-FULL.md: all 28 prior isolated world-save tests passed;
LWJGL 3 intermittent GL errors and previously reported LAN exit crash remain
unresolved. Optional optimization bundle did not improve the prior stationary
scene throughput overall. Do not enable by default.

## Remaining release checks

Minecraft Services rejected the newly registered application with HTTP 403.
Until the AppID is authorized, official authenticated multiplayer testing remains
blocked. Retest real authenticated play on both backends with fixes off/on.
Check joining, chunk loading, movement, inventory, resource packs, chat,
disconnect, reconnect and clean shutdown. Do not infer this from status alone.

Reproduce: test-online-compat.ps1 (static audit); add -Server <hostname> for
the status-only test against an authorized designated server.
