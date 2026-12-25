# Development environment

This document describes how the development environment for the c0de mod is set up. The mod supports Fabric and NeoForge. Development starts on Minecraft 1.21.1; all newer releases (1.21.x and the year-based versions 26.x) are added later.

## Overview

| Place | Purpose |
|---|---|
| Windows workstation | Writing code, building with Gradle, unit tests, running the Minecraft client of both loaders for manual tests (development runs and Modrinth App profiles) |
| Development VM (`doener@192.168.178.103`, Debian 13) | Linux builds, dedicated test servers in Docker, automated integration tests, headless client tests |
| GitHub Actions | Build and test of every push and pull request for all loaders and Minecraft versions, releases |

## Toolchain decisions

### Multi-loader and multi-version build

The project uses **Stonecutter** to build one source tree for several Minecraft versions and both loaders:
  - Every combination of Minecraft version and loader (e.g. `1.21.1-fabric`, `1.21.1-neoforge`) is a Stonecutter node with its own Gradle subproject.
  - Version- and loader-specific code is kept in the same source files and switched with Stonecutter comments (`//? if fabric {`, `//? if >=26.1 {`).
  - Fabric is built with **Fabric Loom**, NeoForge with **ModDevGradle**. No Architectury API is used, so players don't need an extra library mod.
  - The project is based on the official [stonecutter-template-multiloader](https://github.com/stonecutter-versioning/stonecutter-template-multiloader) (evaluated in task 1.1). It is minimal, uses the plugin [loom-back-compat](https://codeberg.org/KikuGie/loom-back-compat) to build obfuscated (1.21.x) and unobfuscated (26.x) versions with the same script, and doesn't add any runtime dependency. The alternative [multicutter](https://github.com/pajicadvance/multicutter) was rejected: it requires the mods Fzzy Config and Mixson at runtime and adds Kotlin and KSP to the build. Its use of the [Mod Publish Plugin](https://github.com/modmuss50/mod-publish-plugin) for Modrinth is adopted in sprint 11.
  - The committed sources are in the state of the node `1.21.1-fabric` (`vcsVersion`). Before committing, the active node MUST be switched back to `1.21.1-fabric` (`./gradlew "Reset active project"`).
  - Minecraft APIs that changed between the versions are wrapped in few places (task 12.1): the package `compat` (NBT, saving, players, chunk tickets), `client/ClientCompat`, `client/Canvas` with `C0deBlockEntityRenderer` (the renderers draw on a canvas; since 1.21.11 block entity and entity renderers submit render states) and `gametest/TestCompat`. Simple renames are Stonecutter string replacements in `stonecutter.gradle.kts`.
  - Data whose format changed is in `src/main/versioned/<topic>/<first version>/` (e.g. `recipes/1.21.2`): of every topic, the build adds the newest directory whose version is not newer than the node (`buildSrc/VersionedResources.kt`). `scripts/generate_content.py` writes all of them.
  - The development runs of 1.21.1 use `run/fabric` and `run/neoforge`, other versions `run/fabric-<version>` and `run/neoforge-<version>`, because the mods in the mods folders only work for one version.

In addition, the interpreter is a separate Gradle module **`core`** written in plain Java without any Minecraft or loader dependency. Its sources are compiled directly into every node (they are added as source directory), so no jar-in-jar is needed for it; the module itself exists to compile and test them in isolation. It contains the line model, parser, type system, expression evaluator, cursor state machine, built-in functions and the libraries c0de/math, c0de/strings and c0de/time. Most of the language can therefore be developed and tested with plain JUnit, independently of Minecraft versions. The Minecraft modules translate blocks in the world into the line model of `core` and execute the cursor.

### Mappings

Minecraft 26.1 and newer are no longer obfuscated, and Fabric has stopped maintaining its Yarn mappings. To keep porting cheap, the code uses **Mojang's official names from the start**, with Parchment for parameter names on 1.21.x. Code written for 1.21.1 then uses the same names as 26.x.

### Java

| Minecraft | Java |
|---|---|
| 1.21.1 – 1.21.11 | 21 |
| 26.1 and newer | 25 |

The build uses Gradle toolchains. Gradle downloads missing JDKs automatically (foojay resolver), so each node is compiled with the right Java version. The Gradle daemon itself runs on **Java 25**, because Fabric Loom 1.18 requires it; `gradle/gradle-daemon-jvm.properties` declares this, so Gradle starts the daemon with Java 25 (and downloads it if necessary) even if it is launched with an older Java. NeoForge for 26.x needs Gradle 9.1 or newer.

### Library versions

Versions of Minecraft, Fabric Loader, Fabric API, NeoForge, Parchment and the Gradle plugins are pinned per node in the Stonecutter configuration of the repository. They are taken from the official sources when a node is added or updated:
  - Fabric: <https://fabricmc.net/develop/>
  - NeoForge: <https://projects.neoforged.net/neoforged/neoforge>
  - Parchment: <https://parchmentmc.org/docs/getting-started>

Dependabot proposes updates of the GitHub Actions and the Gradle plugins as pull requests (task 1.7). It doesn't understand `stonecutter.properties.toml`, so the versions of Minecraft, the loaders, Fabric API and Parchment are updated manually from the sources above, at the latest at the start of every sprint.

### Third-party libraries

YAML (for TO_YAML/FROM_YAML and the c0de disk) needs SnakeYAML Engine (YAML 1.2), which also parses JSON (see concept review §13). It is embedded in the mod jar with the jar-in-jar mechanisms of both loaders (`include` in Loom, `jarJar` in ModDevGradle), so players don't need to install anything else.

The persistent vault (task 16.7) needs [kdbx](https://github.com/hudeany/kdbx) (`de.soderer:kdbx`, MIT) to read and write KeePass files and Bouncy Castle (`org.bouncycastle:bcprov-jdk18on`, MIT) for Argon2 and ChaCha20; only the client uses them, the server only stores the encrypted files. They are not embedded as jars: Bouncy Castle alone has 6 MiB, of which the vault uses a few classes. The project `vaultlib` (task 22.3) builds one jar with the class `VaultFile`, kdbx and the classes of Bouncy Castle that these reach (the Shadow plugin with `minimize()`), moved to the packages `de.joernott.c0de.shaded.*`, so they can't collide with the Bouncy Castle of another mod. The mod nodes compile against that jar and copy its classes into the mod jar. `NOTICE.md` has the licenses. After an update of one of the libraries, the GameTests of the vault (`VaultTests`) show whether a class is missing: they create and open vaults with the classes of the build.

## Windows workstation

### Software

| Software | Notes |
|---|---|
| JDK 21 | Already installed (Oracle Java 21.0.8). Eclipse Temurin 21 is recommended because CI uses it too. JDK 25 is downloaded by Gradle when 26.x nodes are built. |
| Git, GitHub CLI (`gh`) | For the repository and for checking CI results |
| IntelliJ IDEA Community + plugin "Minecraft Development" | Recommended IDE: understands Mixins, access wideners, mod metadata and Stonecutter run configurations |
| Visual Studio Code + "Extension Pack for Java" + "Gradle for Java" | Possible alternative. Mixin support is weaker; runs are started as Gradle tasks |
| Python 3 | Already installed (`py` on Windows); used for the documentation scripts and the generators of the resources |

### Daily work

  - `./gradlew :core:test` runs the unit tests of the interpreter. They don't need Minecraft and run in seconds.
  - `./gradlew build` builds and tests all active nodes.
  - Stonecutter selects the *active* node (e.g. `1.21.1-fabric`), whose sources are shown in the IDE. `./gradlew "Set active project to 1.21.1-neoforge"` switches it.
  - `runClient` and `runServer` of each node start Minecraft with the mod in development mode. Two client instances (one per loader) can be connected to the test servers on the VM.
  - `py scripts/generate_content.py` writes the block states, models, loot tables, recipes and language files of the language blocks, and `py scripts/generate_textures.py` writes the placeholder textures. Both loaders use the same generated files. After adding a block to `CodeBlockType`, add it to both scripts and commit the generated files; CI fails if the JSON files are not up to date.
  - Translations of the guide and the handbooks are in `docs/<language>/` with the file names of the English files and the same headings in the same order (task 14.3). Translators keep the link targets of the English text; `py scripts/translation_links.py` then replaces the anchors with those of the translated headings. `generate_content.py` (through `generate_book.py`) writes the pages of the handbooks (`assets/c0de/handbook`, docs/concept/21-handbooks.md) in every language and `docs/<language>/reference/index.md`; `TranslationsTest` in `core` checks headings, programs and links. `python scripts/guide_links.py --write` links the first mention of a term in a section of the guide (e.g. trigger dialog, wrench, IF) to the section that explains it, in English and German; it only adds missing links, so it can run again after the guide changed (then `translation_links.py`).
  - `py scripts/export_models.py [--zip]` exports every block as a glTF model into `build/models/` (and `build/c0de-models-<version>.zip`) for the 3D views of c0de.at; the textures of Minecraft are replaced by stand-ins drawn by the script. It fails if a registered block has no block state. `./gradlew :core:runnerJar` builds the [program runner](runner.md).
  - To test a built jar like a player, add it to a Fabric or NeoForge 1.21.1 profile in the Modrinth App ("Add content" → from file). This also shows how the mod behaves together with other mods from Modrinth.

## Development VM

### Current state

Checked on 2026-10-19: Debian 13 (trixie), 8 CPU cores, 15 GB RAM, Docker 29.8, xvfb, Git. **No JDK.** The disk was increased to 128 GB; the root file system has 107 GB free.

### Disk space

The VM needs more disk space. Estimated demand for this project:

| Item | Size |
|---|---|
| Gradle caches (Minecraft, loaders, mappings) per Minecraft version and loader | 1–2 GB |
| JDK 21 and 25 | 0.7 GB |
| Docker images and server directories per Minecraft version and loader | 1–1.5 GB |
| Headless client installations | 1 GB per version |

With 4–6 Minecraft versions, both loaders and the existing doenerstag data, at least 60 GB are needed. This is covered by the enlarged disk.

### Repository on the VM

The doenerstag repository is shared with the VM via a VirtualBox shared folder. Gradle does not work reliably on `vboxsf` (file locking, slow I/O), so this project uses two locations:
  - a **shared folder** `C:\Users\white\git\minecraft-c0de` → `/home/doener/minecraft-c0de` (read-only is sufficient). It gives the VM direct access to jars built on Windows, without copying.
  - a **native clone** in `/home/doener/src/minecraft-c0de` for Linux builds and integration tests, which checks out the branch to be tested from GitHub (`git fetch && git checkout <branch>`).

### Provisioning

The script `contrib/setup_dev_vm.sh` (task 1.8) defines the VM environment, like `contrib/setup_dev_pipeline.sh` does for doenerstag. A tool the tests need that the script doesn't install is a defect in the script. It
  1. installs Eclipse Temurin 21 and 25 from the Adoptium APT repository,
  2. installs `jq`, `rsync` and `xvfb` (RCON commands are sent with `rcon-cli`, which is part of the server image),
  3. creates `/home/doener/src/minecraft-c0de` and clones the repository,
  4. pulls the Docker image `itzg/minecraft-server` (Java 21 and Java 25 variants),
  5. installs HeadlessMC for headless client tests,
  6. checks that the shared folder is mounted.

### Test servers

`contrib/docker/compose.yaml` (task 1.9) starts one dedicated server per loader and Minecraft version with the image [`itzg/minecraft-server`](https://docker-minecraft-server.readthedocs.io/):

| Service | Loader | Port |
|---|---|---|
| `c0de-1.21.1-fabric` | Fabric (with Fabric API) | 25565 |
| `c0de-1.21.1-neoforge` | NeoForge | 25566 |
| `c0de-1.21.11-fabric`, `c0de-1.21.11-neoforge` | Fabric, NeoForge | 25568, 25569 |
| `c0de-26.1.2-fabric`, `c0de-26.1.2-neoforge` | Fabric, NeoForge | 25570, 25571 |
| `c0de-26.2-fabric`, `c0de-26.2-neoforge` | Fabric, NeoForge | 25572, 25573 |
| `c0de-26.3-fabric`, `c0de-26.3-neoforge` | Fabric, NeoForge | 25574, 25575 |

  - The servers of 26.x use the image with Java 25 (`itzg/minecraft-server:java25`).
  - The VM can't run all servers at once (16 GB of memory, about 2 GB per server): start the ones you need, e.g. `docker compose -f contrib/docker/compose.yaml up -d c0de-26.3-fabric c0de-26.3-neoforge`. `smoke.sh` and `deploy.sh` take nodes as arguments; without them, `smoke.sh` tests all nodes (one server after the other) and `deploy.sh` updates the running servers. Both only touch the servers they work on, the other servers and their worlds stay.

  - `EULA=TRUE`, `TYPE=FABRIC` or `TYPE=NEOFORGE`, `VERSION=1.21.1`, loader versions pinned like in the build.
  - `contrib/itest/smoke.sh` copies the built mod jars to `contrib/docker/mods/<node>/`, which is mounted into `/mods`, and starts the servers.
  - The VM sometimes gets no CPU from its Windows host for minutes, e.g. when Windows runs out of memory (the kernel of the VM then logs a soft lockup or RCU stalls). The Minecraft watchdog would stop the servers after such a pause, so they run with `MAX_TICK_TIME: -1` (task 18.3). Keep enough memory free on the host, and check `sudo journalctl -k | grep -i -e lockup -e rcu` on the VM when a server stopped by itself.
  - RCON is only used inside the containers: `docker compose -f contrib/docker/compose.yaml exec c0de-1.21.1-fabric rcon-cli <command>`.
  - `ONLINE_MODE=false`, so development clients from Windows can connect without a Microsoft account check; the ports are only reachable in the local network.
  - Server data is stored in volumes that the integration tests can reset.
  - `contrib/itest/deploy.sh` puts newly built jars onto the running servers and keeps their worlds. The smoke test resets the worlds of the tested servers; with `KEEP_SERVERS=1` it restores the programs saved with the c0de disk and the operators afterwards (`contrib/itest/backup.sh`, backups in `contrib/docker/backup/`).

### Integration and client tests

  - **GameTests** (server side) are part of the mod source and run with `runGameTestServer` of both loaders, on the VM and in GitHub Actions. They build sheets with test programs in the c0de dimension, start processes and check results.
  - **RCON scenario tests** (`contrib/itest/`) run against the Docker servers. They cover what GameTests can't easily reach: server restarts with running processes, configuration files, permissions of non-operator players and long-running timers.
  - **Client GameTests** (task 12.4, `FabricClientGameTests`) start a real Fabric client, create a world, check that the c0de dimension is lit and that the blocks of the mod have their textures (screenshots without the magenta of missing textures), and open the trigger dialog and the terminal of a laptop. Fabric API offers them from 1.21.4 on, so they run on 1.21.11 and 26.x: `./gradlew :26.3-fabric:runClientGameTest`; on Linux in a virtual display with software rendering (Loom starts the client in `xvfb-run` itself when xvfb is installed; packages `xvfb libgl1-mesa-dri libglx-mesa0 libegl1 libegl-mesa0 mesa-vulkan-drivers`; 26.3 creates its window with SDL and needs OpenGL or Vulkan). The screenshots are in `versions/<node>/build/clientGameTest/screenshots` and in GitHub Actions in the artifacts `client-screenshots-<node>`. 1.21.1 and NeoForge have no client tests; HeadlessMC is not used.

  - **Render checks** (task 22.2, `client/RenderCheck`) compare screenshots: `scripts/rendercheck_camouflage.sh <node>...` starts a development client of each node (`runRenderCheck`, muted, on the Windows workstation), which creates a flat world, runs the commands of `contrib/rendercheck/camouflage.txt` and takes screenshots of a wall of real blocks and of the same wall with camouflaged trigger and display blocks. `scripts/compare_screenshots.py` compares them pixel by pixel; the script also compares two screenshots of the real wall, which must not differ either (clouds are off and the wall is lit by daylight, because the light of blocks flickers). Other scenes: `./gradlew :<node>:runRenderCheck -PrenderCheck=<script>`.

The smoke test (`contrib/itest/smoke.sh`) also runs a process scenario (`contrib/itest/process_scenario.sh`): it builds a program on sheet 0 with `setblock` commands, starts it with a trigger block (redstone) and a timer block, and restarts the server while a third process runs, which must continue afterwards.

## GitHub Actions

| Workflow | Trigger | Content |
|---|---|---|
| `build.yml` | Push, pull request | Matrix over all active nodes (Minecraft version × loader): build, unit tests of `core`, GameTests with `runGameTestServer`, upload of the jars as artifacts. A Windows job runs the `core` tests to catch platform-specific problems (line endings, paths). |
| `integration.yml` | Push to `main` and sprint branches, manually | Starts the Docker test servers on the Ubuntu runner (Docker is available there) and runs the RCON scenario tests. |
| `release.yml` | Tag `v*` | Builds all nodes, creates a GitHub release with all jars and publishes them to Modrinth and CurseForge. The tokens are stored as repository secrets `MODRINTH_TOKEN` and `CURSEFORGE_TOKEN`. |
| `curseforge.yml` | Manually (`gh workflow run curseforge.yml -f version=<version>`) | Publishes a version that is already released on GitHub to CurseForge, with the jars of its GitHub release (task 15.11; for the versions released before CurseForge). `mod.version` on the branch must be that version. |

All workflows use `actions/setup-java` (Temurin) and `gradle/actions/setup-gradle` for caching. Every check is reported as an annotation, so failures are readable without opening the job logs.

### Releasing a version

The jars are published with the [Mod Publish Plugin](https://modmuss50.github.io/mod-publish-plugin/) (`publishMods` in both build scripts): one Modrinth version and one CurseForge file per node, named `<mod.version>+<Minecraft version>-<loader>`, as beta for 0.x versions (alpha until 0.5.0), with the environment "client and server" (on CurseForge: client and server required), and Fabric API as required dependency. Without both secrets and both project IDs, `./gradlew :<node>:publishMods` is a dry run that prints what it would publish. With `-Ppublish.released_jars=<folder>`, the jars in that folder are published instead of the ones the build makes.

  1. Once: create the Modrinth project (description from `docs/modrinth.md`, icon `docs/images/logo.png`, 256 × 256 pixels; the vector logo `docs/images/logo.svg` is written by `scripts/generate_logo.py`, the same picture is the icon of the mod in the mod lists), put its ID into `publish.modrinth_id` in `stonecutter.properties.toml` and store a Modrinth token with the scope to create versions as repository secret `MODRINTH_TOKEN`. The same for CurseForge (task 15.11): the project (ID 1800913; its logo must be 400 × 400 pixels) in `publish.curseforge_id`, an API token as secret `CURSEFORGE_TOKEN`. CurseForge reviews a new project only once it has files.
  2. Set `mod.version` in `stonecutter.properties.toml` and add the section `## <version>` to `CHANGELOG.md`. Run `./gradlew "Refresh active project"`, so that `C0de.VERSION` of the active node has the new version too (`scripts/check-version.sh` checks it in CI); it becomes the changelog on Modrinth and the notes of the GitHub release.
  3. Fast-forward `main`, then tag and push: `git tag v<version> && git push origin v<version>`. `release.yml` checks that the tag matches `mod.version`, builds and tests all nodes, publishes them to Modrinth and CurseForge and creates the GitHub release (a pre-release for 0.x versions).

### Adding a Minecraft version

Every new Minecraft release becomes a new node (task 12.5). The steps, in the order that worked for 1.21.11 and 26.x:

  1. **Versions.** Look up the versions for the release: Fabric Loader and Fabric API (https://fabricmc.net/develop/), NeoForge (https://projects.neoforged.net/neoforged/neoforge), Parchment for obfuscated versions (none needed since 26.1).
  2. **Node.** Add `match("<version>", "fabric", "neoforge")` in `settings.gradle.kts` and the tables `["<version>"]`, `[fabric."<version>"]` and `[neoforge."<version>"]` in `stonecutter.properties.toml` (`mod.mc_releases`, `mod.mc_compat`, `deps.*`; a newer Fabric Loader goes into the version table).
  3. **Compile.** `./gradlew :<version>-fabric:compileJava` lists all errors at once (`-Xmaxerrs`). For the new API, decompile Minecraft with `./gradlew :<version>-fabric:genSources` (the sources jar is in `.gradle/loom-cache/minecraftMaven`) and read the sources of NeoForge (`neoforge-<version>-sources.jar` in the Gradle cache) and the class files of Fabric API.
  4. **Port.** Keep the version differences in few places:
     - renamed classes, packages and methods: Stonecutter replacements in `stonecutter.gradle.kts` (they work in both directions, so the strings must be unique, e.g. `graphics.drawString(` instead of `drawString(`),
     - changed calls: a method in `compat/Compat`, `client/ClientCompat` or `gametest/TestCompat` with a `//? if >=<version> {` block,
     - changed overrides: a conditional method header (see the screens and `C0deBlockEntityRenderer`),
     - rendering: the renderers draw on a `Canvas`; a new way of drawing is a new implementation of it.
     Conditions inside a block that is already disabled use `/^ ... ^/` instead of `/* ... */`.
  5. **Data.** Data whose format changed goes into `src/main/versioned/<topic>/<first version>/`, written by `scripts/generate_content.py` (recipes, biome, block models, atlases, the access widener). The dimension type is generated in `DimensionTypeJson` and `SettingsPack`.
  6. **Test.** GameTests on both loaders (`runGametest`, `runGameTestServer`), the Fabric client GameTests (`runClientGameTest`) and the smoke test on the VM (`contrib/itest/smoke.sh <version>-fabric <version>-neoforge`); then the development clients: the c0de dimension, the shapes of the blocks, the line numbers, displays, terminals and dialogs.
  7. **CI and servers.** Add the nodes to the matrices of `build.yml` (also `client` for Fabric), `integration.yml` and `release.yml`, and the servers to `contrib/docker/compose.yaml` (the next free ports, the Java image of the version).
  8. **Release.** Add the version to `README.md` and `docs/modrinth.md`, then release as described above.

Found while porting to 1.21.11 and 26.x, worth checking first in a new version: the dimension can turn dark (ambient light), item textures in block models (separate atlases), the GameTest framework, the GUI and input APIs, and how the client creates its window (software rendering in CI).

## Setup steps

1. ~~Increase the VM disk~~ (done: 128 GB).
2. ~~Add the VirtualBox shared folder `minecraft-c0de`~~ (done, mounted at `/home/doener/minecraft-c0de`).
3. ~~Run `contrib/setup_dev_vm.sh` on the VM~~ (done on 2026-10-19; run it again after changes of the script).
4. Install IntelliJ IDEA Community with the Minecraft Development plugin on Windows (optional, if VS Code is not enough).
5. Create the c0de project on Modrinth, create a personal access token with the scope to upload versions and store it as GitHub secret `MODRINTH_TOKEN` (only needed before the first release, sprint 11).

## Running the tests on the VM

```sh
cd ~/src/minecraft-c0de
git fetch && git checkout <branch> && git pull
./gradlew build                      # build, unit tests
./gradlew :1.21.1-fabric:runGametest :1.21.1-neoforge:runGameTestServer
contrib/itest/smoke.sh               # dedicated servers in Docker
```

Found with the release 0.7.3 (task 22.5):

  - The GameTests of Fabric keep their test world (`versions/<node>/build/gametest/world`). A run that failed or was stopped, or a run of months ago, can leave a sheet or a process behind, and a test fails with a message like "The sheet is not empty": delete the folder and run the tests again.
  - `contrib/itest/smoke.sh` resets the volumes of the servers it tests and replaces the jars in `contrib/docker/mods/<node>`. To keep the worlds and mods of the test servers, save the folder `contrib/docker/mods`, run the test as another Compose project (`COMPOSE_PROJECT_NAME=c0desmoke contrib/itest/smoke.sh`) and put the folder back. A server that needs longer than ten minutes to install gets more time with `TIMEOUT_SECONDS`.
  - If the downloads of the VM are slow although the computer it runs on is fast, and `/sys/class/net/enp0s3/statistics/rx_length_errors` grows, the network adapter of the computer merges received segments (Receive Segment Coalescing), which a bridged VM can't take: `Disable-NetAdapterRsc` for that adapter on the computer (task 22.5.1).
