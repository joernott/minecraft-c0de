// The file of the persistent vault (task 16.7) with its libraries, in the form the mod jars contain them
// (task 22.3): the class VaultFile, kdbx, and of Bouncy Castle only the classes kdbx uses for Argon2, ChaCha20 and
// Salsa20 (about 40 of 5800 classes, 50 KiB instead of 6 MiB). The libraries are moved to packages of c0de, so
// they can be a part of the mod jar without colliding with the Bouncy Castle of another mod. The mod nodes
// compile against the shaded jar and copy its classes into their jars (build.fabric.gradle.kts,
// build.neoforge.gradle.kts).
plugins {
    `java-library`
    // https://gradleup.com/shadow/
    id("com.gradleup.shadow") version "9.6.1"
}

repositories {
    mavenCentral()
}

java {
    toolchain {
        // The lowest Java version of all nodes (Minecraft 1.21.x)
        languageVersion = JavaLanguageVersion.of(21)
    }
}

dependencies {
    implementation("de.soderer:kdbx:26.1.14")
    implementation("org.bouncycastle:bcprov-jdk18on:1.87")
}

tasks.shadowJar {
    archiveClassifier = "shaded"
    relocate("de.soderer.utilities.kdbx", "de.joernott.c0de.shaded.kdbx")
    relocate("org.bouncycastle", "de.joernott.c0de.shaded.bouncycastle")
    // Only the classes that VaultFile reaches. The GameTests of the vault (VaultTests) create and open vaults
    // with the classes of the mod jar: they fail if a class is missing after an update of a library
    minimize()
    // Only classes: no signatures of the original jars (they don't fit the changed classes), no variants for
    // newer Java versions (the base classes work everywhere), no messages of parts that are not used.
    // The licenses are in NOTICE.md
    exclude("META-INF/**", "module-info.class", "**/package-info.class", "**/*.properties", "LICENSE.txt")
}

// The shaded jar for the mod nodes
val shaded by configurations.creating {
    isCanBeConsumed = true
    isCanBeResolved = false
}

artifacts {
    add(shaded.name, tasks.shadowJar)
}
