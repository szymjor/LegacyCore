# LegacyCore 0.1.1

An experimental, independent mod loader and performance framework for Minecraft Java Edition 1.8.9, built from scratch without Forge, Fabric, Mixin, or LaunchWrapper.

LegacyCore does not include Minecraft or its assets.

## Prototype features

- Bootstrap with argument forwarding to the game's main class.
- A custom class loader that can transform game classes before definition.
- JAR mod discovery through `legacycore.properties`, dependency ordering, and detection of missing dependencies, cycles, and duplicate IDs.
- Minimal public API v1 and an example mod.
- Java 8 bytecode compiled using JDK 9 or later; synthetic tests run on JDK 21 and Java 8.
- Optional official launcher profile generator that refuses to overwrite an existing profile or loader installation.

## Quick start: Prism Launcher (recommended)

1. Build the project using the instructions below.
2. Create a separate vanilla Minecraft 1.8.9 instance in Prism Launcher and launch it once without LegacyCore.
3. In the instance's Java settings, select a current Java 8 runtime. Enable instance-specific JVM arguments and append the following argument without removing existing options:

   ```text
   -javaagent:C:\path\to\dist\legacycore-loader-0.1.1.jar
   ```

   If the path contains spaces, quote the entire argument. Do not apply it globally or to a Forge profile.
4. Launch the instance and look for `LegacyCore 0.1.1 AGENT READY` in the launcher console.
5. The agent creates a `legacycore-mods` directory in the game directory. Copy `dist/hello-mod.jar` into that directory and restart. The example mod should log `Hello from an independent mod!`.
6. If the JVM working directory differs from the game directory, provide the directory explicitly after an equals sign:

   ```text
   -javaagent:C:\path\to\dist\legacycore-loader-0.1.1.jar=C:\path\to\game-directory
   ```

   Remove the JVM argument to return to a vanilla instance.

Modrinth App 0.24.0 rejects custom `-javaagent` arguments as launcher-managed options; see [modrinth/code#8584](https://github.com/modrinth/code/issues/8584). This method does not currently work in that launcher.

## Alternative: official Minecraft Launcher (experimental)

1. Install and launch the unmodified Minecraft 1.8.9 version once.
2. Build the project, then run this command from the project directory in PowerShell:

   ```powershell
   .\install-profile.ps1 -MinecraftRoot "$env:APPDATA\.minecraft"
   ```

3. Restart the launcher and create a new installation using `legacycore-1.8.9-0.1.1`. Set a separate game directory, such as `%APPDATA%\.minecraft-legacycore`, and a current Java 8 runtime.
4. Launch the installation. Optionally place `dist/hello-mod.jar` in its `legacycore-mods` directory.
5. Review the launcher console. The bootstrap forwards authentication arguments without logging them.

This official-launcher profile has not been tested end to end. Do not combine the two bootstrap modes.

## Build and test

A JDK with `javac`, `jar`, and `java` is required. From PowerShell:

```powershell
.\build.ps1 -JavaHome 'C:\path\to\jdk-21'
```

The build produces the loader and example mod in `dist/`, and runs synthetic tests for bootstrap, transformation, dependency ordering, argument forwarding, and invalid dependency graphs. Set `LEGACYCORE_TEST_JAVA8` to a Java 8 executable path to additionally test the agent on Java 8.

## Developing mods

Compile against `dist/legacycore-loader-0.1.1.jar`. Implement `dev.legacycore.api.Mod` and include `legacycore.properties` at the root of your mod JAR:

```properties
id=hello
version=0.1.1
api=1
entrypoint=example.HelloMod
depends=
```

Separate dependency IDs with commas. Use `initialize` to register transformers, not to load game classes. Transformers receive the binary class name and class bytecode, returning modified bytes or `null` to leave the class unchanged.

Agent mode uses the system class loader and `java.lang.instrument`. There is no mod isolation or sandbox. Only install trusted mods: Java JARs execute with your user privileges.

## Verification status

- Synthetic bootstrap and Java agent tests passed, including dependency checks and class transformation.
- Java agent tested on Java 8 and Java 21.
- The locally installed Minecraft 1.8.9 client JAR matched Mojang's published SHA-1 metadata.
- A Java 8 probe loaded the genuine Minecraft main class without invoking it.
- Minecraft 1.8.9 reached client initialization in Prism Launcher with LegacyCore's Java agent configured.
- A separate Java 8 test successfully initialized the example mod from the Prism instance's mod directory.

Full in-game transformation, multiplayer compatibility, and performance gains have not been verified. Newer Java runtimes (21/25) are not guaranteed to work with the game itself.

## Roadmap and limitations

- Add a lifecycle event system, version-specific mappings, and verified in-game hooks.
- Measure frame times and profile bottlenecks before making performance claims.
- Improve dependency handling, class collision detection, transformation verification, and conflict handling.
- Review security and dependency updates before multiplayer testing.
- Investigate an LWJGL 3 migration and modern Java compatibility after the core is stable.

The prototype currently shares a classpath among mods, has no semantic version ranges or complete remapping layer, and does not provide sandboxing. Modified classes do not retain the original publisher's signer identity.

## Repository branches

- `main`: verified baseline (0.1.1).
- `develop`: ongoing development toward 0.2.0.

Game files, player data, local logs, account data, compiled binaries, and downloaded build dependencies are not committed.
