// One Minecraft version of the Forge build with Essential's fork of Architectury Loom; the core (../core) compiles into each jar.
import java.util.Properties

plugins {
    java
    id("gg.essential.loom")
    id("dev.architectury.architectury-pack200")
    id("com.github.johnrengelman.shadow")
}

val baseGroup: String by project
val mcVersion: String by project
val mappingsVersion: String by project
val forgeVersion: String by project
val modid: String by project
// The mod version and the description come from the modern build; -Pmod_version sets a different version, as in the modern build.
val modernProperties = Properties().apply { rootProject.file("../modern/gradle.properties").inputStream().use { load(it) } }
val modVersion = providers.gradleProperty("mod_version").orNull ?: modernProperties.getProperty("mod_version")
val settingsUiVersion = modernProperties.getProperty("settings_ui_version")

version = "$modVersion+$mcVersion"

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(8))
}

val includeHarness: Boolean by extra
val harnessSources = rootProject.file("../harness-sources.txt").readLines().filter { it.isNotEmpty() && !it.startsWith("#") }

sourceSets.main {
    java.srcDir(rootProject.file("src/main/java"))
    java.srcDir(rootProject.file("../core/src/main/java"))
    resources.srcDir(rootProject.file("src/main/resources"))
    resources.srcDir(rootProject.file("../core/src/main/resources"))
    if (includeHarness) {
        java.srcDir(rootProject.file("../core/src/harness/java"))
    } else {
        java.srcDir(rootProject.file("../core/src/release/java"))
        java.exclude(harnessSources)
        resources.exclude(harnessSources)
    }
    output.setResourcesDir(sourceSets.main.flatMap { it.java.classesDirectory })
}

loom {
    launchConfigs {
        "client" {
            property("mixin.debug", "true")
            arg("--tweakClass", "org.spongepowered.asm.launch.MixinTweaker")
        }
    }
    runConfigs {
        remove(getByName("server"))
    }
    forge {
        pack200Provider.set(dev.architectury.pack200.java.Pack200Adapter())
        mixinConfig("mixins.$modid.json")
    }
    mixin {
        defaultRefmapName.set("mixins.$modid.refmap.json")
    }
}

repositories {
    exclusiveContent {
        forRepositories(
            mavenLocal(),
            maven("https://wvvern.github.io/maven/"),
        )
        filter { includeGroup("dev.settingsui") }
    }
    mavenCentral()
    maven("https://repo.spongepowered.org/maven/")
}

val shadowImpl: Configuration by configurations.creating {
    configurations.implementation.get().extendsFrom(this)
}

dependencies {
    minecraft("com.mojang:minecraft:$mcVersion")
    mappings(mappingsVersion)
    forge(forgeVersion)

    // The runtime and the processor cannot be one version.
    // The runtime is 0.7.11 because it has its own ASM (org.spongepowered.asm.lib, which LegacySkyPatch, MixinPlugin and
    // OptiFineRenderPatch use): 0.8 needs ASM 5.2 (ClassRemapper), and Forge 1.8.9 has ASM 5.0.3.
    // The processor is 0.8.5 because the 0.7.11 processor fails on the obfuscation service that Loom adds (AbstractMethodError).
    // 0.7.11 stops the game for a method that is missing, also with require = 0, which covers only the target of the @At there.
    val mixinRuntime = "org.spongepowered:mixin:0.7.11-SNAPSHOT"
    val mixinProcessor = "org.spongepowered:mixin:0.8.5-SNAPSHOT"
    shadowImpl(mixinRuntime) {
        isTransitive = false
    }
    annotationProcessor(mixinProcessor)

    shadowImpl("dev.settingsui:settings-ui-core:$settingsUiVersion") { isTransitive = false }
    shadowImpl("dev.settingsui:settings-ui-mc-$mcVersion:$settingsUiVersion") { isTransitive = false }
    if (includeHarness) {
        shadowImpl("dev.settingsui:settings-ui-harness:$settingsUiVersion") { isTransitive = false }
        shadowImpl("dev.settingsui:settings-ui-mc-$mcVersion:$settingsUiVersion:harness") { isTransitive = false }
    }
}

tasks.withType(JavaCompile::class) {
    options.encoding = "UTF-8"
}

tasks.withType(org.gradle.jvm.tasks.Jar::class) {
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
    archiveBaseName.set("$modid-forge")
    manifest.attributes.run {
        this["FMLCorePluginContainsFMLMod"] = "true"
        this["ForceLoadAsMod"] = "true"
        this["TweakClass"] = "org.spongepowered.asm.launch.MixinTweaker"
        this["MixinConfigs"] = "mixins.$modid.json"
    }
}

// The client mixins are the classes of the mixin package in the shared source and in the source of this version, in ASCII order.
val mixins = listOf(rootProject.file("src/main/java"), file("src/main/java"))
    .flatMap { root ->
        fileTree(root) {
            include("dev/albedo/legacy/mixin/*.java")
            if (!includeHarness) exclude(harnessSources)
        }.files
    }
    .map { it.name.removeSuffix(".java") }
    .sorted()
    .joinToString(",\n    ") { "\"$it\"" }

tasks.processResources {
    from(rootProject.file("../LICENSE"))
    from(shadowImpl.elements.map { jars -> jars.map { zipTree(it) } }) {
        include("LICENSE.txt")
        into("META-INF/licenses")
        rename { "Mixin-LICENSE.txt" }
    }
    inputs.property("mixins", mixins)
    inputs.property("version", project.version)
    inputs.property("mcversion", mcVersion)
    inputs.property("modid", modid)
    inputs.property("baseGroup", baseGroup)
    for (key in listOf("mod_description", "mod_author", "mod_homepage")) inputs.property(key, modernProperties.getProperty(key))
    filesMatching(listOf("mcmod.info", "mixins.$modid.json")) {
        expand(inputs.properties)
    }
}

val remapJar by tasks.named<net.fabricmc.loom.task.RemapJarTask>("remapJar") {
    archiveClassifier.set("")
    from(tasks.shadowJar)
    input.set(tasks.shadowJar.get().archiveFile)
}

tasks.jar {
    archiveClassifier.set("without-deps")
    destinationDirectory.set(layout.buildDirectory.dir("intermediates"))
}

tasks.shadowJar {
    destinationDirectory.set(layout.buildDirectory.dir("intermediates"))
    relocate("dev.settingsui", "dev.$modid.settingsui")
    // processResources files the license of the shaded Mixin runtime apart from the license of the mod.
    exclude("LICENSE.txt")
    // The annotation processor of Mixin works only while a mod compiles.
    exclude("org/spongepowered/tools/obfuscation/**", "META-INF/services/javax.annotation.processing.Processor", "META-INF/services/org.spongepowered.tools.*")
    archiveClassifier.set("non-obfuscated-with-deps")
    configurations = listOf(shadowImpl)
}

tasks.assemble.get().dependsOn(tasks.remapJar)

// Loom 0.10's own runClient fails Gradle 8's task validation, so this runs the same launch.cfg as a plain JavaExec on Java 8.
tasks.register<JavaExec>("runClientDev") {
    group = "minecraft"
    description = "Starts the $mcVersion Forge dev client."
    // Only downloadAssets extracts the LWJGL natives of a Minecraft version that the shared Loom cache does not have.
    dependsOn("classes", "downloadAssets")
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("net.fabricmc.devlaunchinjector.Main")
    workingDir = file("run")
    doFirst { workingDir.mkdirs() }
    javaLauncher.set(javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(8)) })
    jvmArgs(
        "-Dfabric.dli.config=${file(".gradle/loom-cache/launch.cfg").absolutePath}",
        "-Dfabric.dli.env=client",
        "-Dfabric.dli.main=net.minecraft.launchwrapper.Launch",
    )
    // -Pharness=<dir> enables the file-driven test harness (see core Harness) at the size -Pharness_window=<w>x<h>.
    if (project.hasProperty("harness")) {
        systemProperty("albedo.harness", File(project.property("harness") as String).absolutePath)
        val (width, height) = (project.findProperty("harness_window") ?: "1600x900").toString().split("x")
        args("--width", width, "--height", height)
    }
}

extra["runTaskName"] = "runClientDev"
if (project.hasProperty("harnessLaunchScript")) apply(from = file(project.property("harnessLaunchScript") as String))
