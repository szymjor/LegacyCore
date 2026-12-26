# LegacyCore development rules

## Multiplayer compatibility is a release requirement

- User decision 2026-12-26: defer sign-in and authenticated multiplayer work until Mojang responds. Do not retry approval or sign-in during ordinary 0.5.0 client optimization work. Keep static compatibility checks and the public-release gate; use only isolated local tests meanwhile.

- Keep Minecraft Java Edition 1.8.9 protocol 47, vanilla packet encodings,
  handshake, login, encryption, compression, authentication, session/ownership
  validation, resource-pack protocol, and server-facing behavior unchanged.
- Limit changes to verified client-side rendering, audio, input compatibility,
  diagnostics and performance work. Never change movement, attack timing,
  reach, gameplay simulation, packet timing/scheduling rules or anti-cheat behavior.
- Keep optional optimizations independently disableable, default off until
  demonstrated safe. The normal launcher uses only LWJGL 3; keep LWJGL 2 as an archived rollback and test-only comparison baseline. LWJGL 3 remains a development preview.
- Multiplayer-first decision: freeze Guava, Netty, Authlib and the original online
  dependency set. Skip their migrations unless explicitly reconsidered by the user.
  Gson/JNA/Log4j experiments stay local-only and disabled by default; retain evidence.
- Do not upgrade Netty or Authlib without a separate, verified compatibility
  migration. Do not copy game assets or use another application's identity.
- Before a release, run test-online-compat.ps1 to audit real bytecode from
  the locally owned client and compare against a no-agent baseline. If a
  designated server is available, supply -Server for status-only validation.
- Status success is not a successful authenticated multiplayer join. Once
  approved Microsoft/Minecraft authorization is available, verify real join,
  movement, chat, entities, inventory, resource packs, disconnect/reconnect
  and clean shutdown with fixes off and on, on LWJGL 3; compare the historical LWJGL 2 baseline only when diagnosing a regression.
- Do not use the development-only unauthenticated mode to test public server
  gameplay or represent it as compliant with the Minecraft API approval rules.
  Public releases must require verified legitimate ownership and authentication.
- Document regressions, tests and remaining limitations honestly in English.
## Workspace hygiene and usage efficiency

- Before each substantial development, build, migration or test batch, inspect
  the project for obsolete, reproducible temporary build outputs and duplicate
  test artifacts. Retain the latest useful baseline, failure diagnostics and
  summarized verification results before removing confirmed disposable files.
- Keep working source, user worlds, profiles, credentials, configuration,
  current distribution files, dependency caches and archived releases intact.
  Never delete uncertain or non-reproducible data without asking the user.
- Prefer narrowly scoped listings and relevant log excerpts over recursive
  scans or repeatedly reading large files; reuse verified results to reduce
  unnecessary context, tool calls and processing. Cleanup may reduce future
  processing, but does not restore already consumed usage allowance.

## Lean development workflow

- Start from PROJECT_STATE.md at the workspace root; read additional source or
  reports only when relevant to the specific task. Keep that state concise and
  update it after each completed milestone or changed blocker.
- Work in small, independently reversible changes. Run targeted smoke/regression
  tests for the changed component; expand testing when there is a failure,
  cross-component risk, networking/authentication/security change, or release.
- Run the full compatibility and regression suite before a release. Never skip
  a required safety, security or protocol check merely to save usage.
- Keep command output bounded: summarize passing tests and extract the relevant
  error context only. Avoid duplicate builds, downloads, broad recursive scans,
  and repetitive searches; reuse pinned dependencies and valid measurements.
- Batch independent operations where safe and choose a proportionate level of
  analysis for the task. Avoid unnecessary user questions and verbose replies.
- Retain the reference build, unique failure evidence, reproducibility scripts,
  summarized test results, and all user data. Remove only verified disposable
  duplicate artifacts under explicitly checked workspace paths.
