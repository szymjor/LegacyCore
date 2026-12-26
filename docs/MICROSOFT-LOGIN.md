# Microsoft sign-in (LegacyCore 0.4.0)

The native Rust launcher uses Microsoft OAuth authorization code + PKCE (S256),
a loopback callback, Windows HTTPS, Xbox Live, XSTS, Minecraft Services,
Java entitlement verification and the Minecraft Java profile. No Modrinth
integration or third-party launcher identity is required.

## Register the application

1. Open https://entra.microsoft.com/ and sign in with your own Microsoft account.
   Access to an Entra tenant and permission to register an application is required.
2. Open **Identity > Applications > App registrations > New registration**.
3. Name: **LegacyCore Launcher**. Supported account types: **Accounts in any
   organizational directory and personal Microsoft accounts**.
4. Under **Authentication > Add a platform**, select **Mobile and desktop
   applications** and add precisely **http://localhost** as the redirect URI.
   Enable **Allow public client flows** in Advanced settings if available.
   Do not create a client secret; the launcher is a public client.
5. Copy **Application (client) ID** (not the directory/tenant ID) into
   a plain UTF-8 file named **msa-client-id.txt** in the project root.
   The launcher uses a random local port; the registration does not need a fixed port.
6. Request access to the Minecraft Java Edition Game Service APIs via
   https://aka.ms/mce-reviewappid (Minecraft's application review process).
   The associated help article is
   https://help.minecraft.net/hc/en-us/articles/16254801392141-New-Java-Edition-Game-Service-API-Review-or-Application-Process .
   The support article was not readable in our live English web retrieval;
   an indexed official translated article describes manual allowlisting.
   If the form cannot be reached, contact enforce@minecraft.net to confirm
   the current application review process.
   Approval is not guaranteed. A 403 at Minecraft Services is not resolved
   by changing OAuth redirect settings.

Suggested truthful description for the application review:
"LegacyCore is an independent Windows launcher and client-side mod loader
for legally owned Minecraft Java Edition 1.8.9. It uses Java 25 and an
experimental LWJGL 3 compatibility layer. Microsoft
sign-in opens the system browser and uses OAuth authorization code flow with
PKCE. The launcher verifies the Minecraft Java entitlement and profile;
tokens are not persisted by the launcher or passed on the Java command line.
The session is passed to the game through an inherited stdin pipe, and
launcher logs redact the Minecraft access token. No passwords or client
secrets are collected."

Microsoft desktop registration documentation:
https://learn.microsoft.com/en-us/entra/identity-platform/scenario-desktop-app-configuration
OAuth authorization code flow:
https://learn.microsoft.com/en-us/entra/identity-platform/v2-oauth2-auth-code-flow

## Use

Run dist/legacycore-launcher.exe and choose **Microsoft sign-in and play**.
The normal launcher uses LWJGL 3 exclusively. **Play locally** remains separate.
CLI: --auth-check verifies the entitlement/profile without starting Minecraft;
--online-play launches the LWJGL 3 backend.
This preview signs in for every launch, does not persist refresh or access
tokens, uses an isolated instance-online directory, and disallows third-party
mods and extra JVM flags in online mode. LegacyCore still uses the local game
cache for game files; authentication does not depend on Prism.

The Java process has console-only logging in online mode. Launcher output is
redacted before being written to disk. A synthetic-token smoke test verifies
the startup and redaction, but does not authenticate to Microsoft or connect
to a real multiplayer server. A valid approved client ID and a real licensed
account are required for an end-to-end online test.

Only share the public Application (client) ID. Never share passwords,
authorization codes, session/access/refresh tokens, or a client secret.

## Local verification - 2026-12-26

- Java 25 loader build and existing fixture tests: PASS.
- Rust tests (PKCE RFC vector, callback state and duplicate rejection, simulated
  successful authentication, 403 and missing entitlement, existing validation): 4/4 PASS.
- Live HTTPS Microsoft discovery endpoint via Windows WinHTTP: PASS.
- Native launcher window creation: PASS.
- Missing client ID: correctly rejected before browser launch.
- Isolated synthetic session: 240-frame real-client startup on LWJGL 3 and LWJGL 2: PASS.
- Both synthetic-session logs contain the redacted session marker; the original
  marker was not found in either instance's text/log files.
- Existing offline LWJGL 3 startup smoke: PASS.
- Real account authentication, entitlement verification against a live account,
  multiplayer login and server compatibility: NOT TESTED (client ID/approval required).
