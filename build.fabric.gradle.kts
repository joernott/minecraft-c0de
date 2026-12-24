plugins {
    // Applies the right Loom variant depending on the Minecraft version
    id("dev.kikugie.loom-back-compat")
    id("me.modmuss50.mod-publish-plugin") version "2.2.1"
}

// DO NOT set group = ...!
version = "${property("mod.version")}+${sc.current.version}"
base.archivesName = "${property("mod.id") as String}-fabric"

val requiredJava: JavaVersion = when {
    sc.current.parsed >= "26.1" -> JavaVersion.VERSION_25
    else -> JavaVersion.VERSION_21
}

// The development runs of 1.21.1 keep their directories (run/fabric, run/neoforge); the other versions get
// their own (e.g. run/fabric-1.21.11), because mods in the mods folders work for one version only
val runSuffix = if (sc.current.version == "1.21.1") "" else "-${sc.current.version}"

repositories {
    maven("https://maven.parchmentmc.org") { name = "ParchmentMC" }
}

// The interpreter is compiled into every node
sourceSets.main {
    java.srcDir(rootProject.file("core/src/main/java"))
    // The schema of the program files (task 15.5)
    resources.srcDir(rootProject.file("core/src/main/resources"))
    // Data whose format changed between the Minecraft versions (buildSrc/VersionedResources.kt)
    versionedResourceDirs(rootProject.file("src/main/versioned")) { sc.current.parsed >= it }
        .forEach { resources.srcDir(it) }
}

// The libraries of the persistent vault, reduced to the used classes and moved to packages of c0de (vaultlib)
val vaultLib by configurations.creating {
    isCanBeConsumed = false
    isCanBeResolved = true
}

dependencies {
    /**
     * Fetches only the required Fabric API modules.
     * @see <a href="https://github.com/FabricMC/fabric">List of Fabric API modules</a>
     */
    fun fapi(vararg modules: String) {
        for (it in modules) modImplementation(fabricApi.module(it, sc.properties["deps.fabric_api"]))
    }

    minecraft("com.mojang:minecraft:${sc.current.version}")
    val parchment = sc.properties.getOrNull("deps.parchment")
    if (parchment != null) {
        mappings(loom.layered {
            officialMojangMappings()
            parchment("org.parchmentmc.data:parchment-${sc.current.version}:$parchment@zip")
        })
    } else {
        // Applies Mojang mappings on obfuscated versions, does nothing on 26.1+
        loomx.applyMojangMappings()
    }

    // Use `mod{dependency type}` even on 26.1+ - loom-back-compat converts them
    modImplementation("net.fabricmc:fabric-loader:${sc.properties.get("deps.fabric_loader")}")
    if (sc.current.parsed > "1.21.1") {
        // Fabric API renamed and merged modules after 1.21.1; newer nodes compile against all of it
        modImplementation("net.fabricmc.fabric-api:fabric-api:${sc.properties.get("deps.fabric_api")}")
    } else fapi(
        "fabric-api-base",
        "fabric-lifecycle-events-v1",
        "fabric-resource-loader-v0",
        "fabric-gametest-api-v1",
        "fabric-rendering-v1",
        "fabric-networking-api-v1",
        "fabric-object-builder-api-v1",
        "fabric-blockrenderlayer-v1",
        "fabric-screen-handler-api-v1",
        "fabric-events-interaction-v0",
        "fabric-model-loading-api-v1",
        // The camouflage in the models of trigger and display blocks (task 22.2)
        "fabric-renderer-api-v1",
        "fabric-block-view-api-v2",
    )
    // Used by core (TO_YAML, FROM_YAML, FROM_JSON), embedded in the mod jar
    include(implementation("org.snakeyaml:snakeyaml-engine:3.2")!!)
    // The persistent vault (task 16.7): KeePass files, read and written only by the client. The jar task copies
    // the classes into the mod jar
    vaultLib(project(mapOf("path" to ":vaultlib", "configuration" to "shaded")))
    implementation(files(vaultLib))

    // Players install the complete Fabric API, which fabric.mod.json requires. Development runs need it too.
    modLocalRuntime("net.fabricmc.fabric-api:fabric-api:${sc.properties.get("deps.fabric_api")}")
}

loom {
    fabricModJsonPath = rootProject.file("src/main/resources/fabric.mod.json")
    // Named mappings before 26.1, official (unobfuscated) names since then (src/main/versioned/accesswidener)
    accessWidenerPath = versionedResourceDirs(rootProject.file("src/main/versioned")) { sc.current.parsed >= it }
        .map { it.resolve("c0de.accesswidener") }
        .single { it.exists() }

    decompilerOptions.named("vineflower") {
        options.put("mark-corresponding-synthetics", "1") // Adds names to lambdas - useful for mixins
    }

    runConfigs.all {
        preferGradleTask = true
        generateRunConfig = true
        runDirectory = rootProject.file("run/fabric$runSuffix")
        // The default heap is too small for 1.21.11 with JEI and Jade while terrain is generated
        jvmArguments.addAll("-Xms2G", "-Xmx6G")
    }

    runs {
        // Fixed user names for multiplayer tests (task 11.11), so that operator rights on the test servers stay
        named("client") {
            programArgs("--username", "Tester1")
        }
        // A second client for multiplayer tests (task 11.11): its own game directory and user name
        register("client2") {
            client()
            programArgs("--username", "Tester2")
            runDirectory = rootProject.file("run/fabric-client2$runSuffix")
        }
        // A client that builds the blocks of a script in a new world and takes screenshots (client/RenderCheck.java,
        // task 22.2): ./gradlew :1.21.1-fabric:runRenderCheck [-PrenderCheck=<script>]
        register("renderCheck") {
            client()
            programArgs("--username", "Tester1")
            runDirectory = rootProject.file("run/fabric-rendercheck$runSuffix")
            val script = providers.gradleProperty("renderCheck").orElse("contrib/rendercheck/camouflage.txt")
            property("c0de.renderCheck", rootProject.file(script.get()).absolutePath)
        }
        // Client GameTests (task 12.4): Fabric API has them since 1.21.4. Not part of `check`, because they need
        // a display (on Linux: xvfb-run ./gradlew :<node>:runClientGameTest)
        if (sc.current.parsed >= "1.21.11") {
            register("clientGameTest") {
                client()
                property("fabric.client.gametest")
                programArgs("--username", "Tester1")
                runDirectory = project.file("build/clientGameTest")
            }
        }
        register("gametest") {
            server()
            jvmArguments.add("-Dfabric-api.gametest")
            jvmArguments.add("-Dfabric-api.gametest.report-file=${project.layout.buildDirectory.get()}/reports/gametest/junit.xml")
            runDirectory = project.file("build/gametest")
        }
    }
}

java {
    withSourcesJar()
    targetCompatibility = requiredJava
    sourceCompatibility = requiredJava

    toolchain {
        vendor = JvmVendorSpec.ADOPTIUM
        languageVersion = JavaLanguageVersion.of(requiredJava.majorVersion)
    }
}

tasks {
    processResources {
        fun MutableMap<String, String>.register(key: String, value: String) {
            inputs.property(key, value)
            set(key, value)
        }

        val props = buildMap {
            register("id", sc.properties["mod.id"])
            register("name", sc.properties["mod.name"])
            register("version", sc.properties["mod.version"])
            register("description", sc.properties["mod.description"])
            register("authors", sc.properties["mod.authors"])
            register("license", sc.properties["mod.license"])
            register("sources", sc.properties["mod.sources_url"])
            register("issues", sc.properties["mod.issues_url"])
            register("minecraft", sc.properties["mod.mc_compat"])
            register("loader", Regex("\\d+\\.\\d+").find(sc.properties.get("deps.fabric_loader"))!!.value)
        }

        filesMatching("fabric.mod.json") { expand(props) }

        exclude("META-INF/neoforge.mods.toml")
    }

    // The classes of the vault libraries are a part of the mod jar (task 22.3)
    named<Jar>("jar") {
        inputs.files(vaultLib)
        from({ vaultLib.map { zipTree(it) } }) { exclude("META-INF/**") }
    }

    // Includes the license file and the notices of the code taken from other projects in the built mod
    withType<Jar> {
        val name = project.property("mod.id")
        inputs.property("mod_id", name)
        from(rootProject.file("LICENSE")) { rename { "${it}_$name" } }
        from(rootProject.file("NOTICE.md")) { rename { "NOTICE_$name.md" } }
    }

    register<Copy>("buildAndCollect") {
        group = "build"
        description = "Builds mod jars and copies results to `build/libs/{mod version}/`"

        inputs.property("version", project.property("mod.version"))
        // loomx.mod(Sources)Jar returns the jar task for the applied loom variant
        from(loomx.modJar.flatMap { it.archiveFile }, loomx.modSourcesJar.flatMap { it.archiveFile })
        into(rootProject.layout.buildDirectory.file("libs/${project.property("mod.version")}"))
    }
}

// Publishing to Modrinth (task 11.12) and CurseForge (task 15.11): `publishMods` is a dry run unless MODRINTH_TOKEN,
// CURSEFORGE_TOKEN and both project IDs are set
publishMods {
    val modVersion = property("mod.version") as String
    val projectId = sc.properties.get("publish.modrinth_id")
    val token = providers.environmentVariable("MODRINTH_TOKEN")
    val curseforgeId = sc.properties.get("publish.curseforge_id")
    val curseforgeToken = providers.environmentVariable("CURSEFORGE_TOKEN")
    // A version that is already released on GitHub is published from the jars of its release
    // (-Ppublish.released_jars=<folder>, .github/workflows/curseforge.yml, task 15.11)
    // The jar task stays the input of the publishing tasks, so the release builds the jars it publishes
    val releasedJars = providers.gradleProperty("publish.released_jars").orNull
    val root = rootProject.layout.projectDirectory
    val releasedJar = "${base.archivesName.get()}-${project.version}.jar"
    if (releasedJars == null) {
        file = loomx.modJar.flatMap { it.archiveFile }
    } else {
        file = root.file("$releasedJars/$releasedJar")
    }
    version = "${modVersion}+${sc.current.version}-fabric"
    displayName = "c0de $modVersion for Fabric ${sc.current.version}"
    changelog = providers.fileContents(rootProject.layout.projectDirectory.file("CHANGELOG.md")).asText
        .map { changelogSection(it, modVersion) }
    // Beta since 0.6.0 (alpha before)
    type = if (modVersion.startsWith("0.")) BETA else STABLE
    modLoaders.add("fabric")
    dryRun = token.zip(curseforgeToken) { modrinth, curseforge -> modrinth.isBlank() || curseforge.isBlank() }
        .map { it || projectId.isBlank() || curseforgeId.isBlank() }.orElse(true)
    modrinth {
        this.projectId = projectId
        accessToken = token
        // c0de must be installed on clients and servers
        environment = CLIENT_AND_SERVER
        minecraftVersions.addAll(sc.properties.get("mod.mc_releases").split(",").map { it.trim() })
        requires("fabric-api")
    }
    curseforge {
        this.projectId = curseforgeId
        accessToken = curseforgeToken
        clientRequired = true
        serverRequired = true
        minecraftVersions.addAll(sc.properties.get("mod.mc_releases").split(",").map { it.trim() })
        requires("fabric-api")
    }
}

// All compile errors at once, which helps when porting to a new Minecraft version
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.addAll(listOf("-Xmaxerrs", "2000"))
}
