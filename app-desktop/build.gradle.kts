import java.time.Duration
import groovy.json.JsonSlurper
import java.util.Properties

plugins {
    application
}

// The desktop dev runtime: the game on a normal JVM, through platform-desktop.
// `./gradlew :app-desktop:run` starts it offline, with its game directory in run/ (git-ignored).

dependencies {
    implementation(project(":client"))
    implementation(project(":platform-desktop"))

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.assertj)
    testRuntimeOnly(libs.junit.launcher)
}

val repoRoot = rootProject.layout.projectDirectory
val minecraftVersion: String = Properties().run {
    repoRoot.file("chromium.properties").asFile.reader().use { load(it) }
    getProperty("minecraft.version")
}
val versionDir = repoRoot.dir("work/cache/versions/$minecraftVersion")

/** This machine's LWJGL natives, as `chromium fetch` downloaded them. */
val nativeJars = run {
    val root = repoRoot.asFile
    providers.fileContents(versionDir.file("natives.txt")).asText.map { text ->
        text.lines().filter { it.isNotBlank() }.map { root.resolve(it.trim()) }
    }.orElse(emptyList())
}

/** The asset index id from the version JSON; `./chromium assets` downloads it. */
val assetIndex = providers.fileContents(versionDir.file("$minecraftVersion.json")).asText.map { text ->
    @Suppress("UNCHECKED_CAST")
    ((JsonSlurper().parseText(text) as Map<String, Any>)["assetIndex"] as Map<String, Any>)["id"] as String
}

application {
    applicationName = "chromium-desktop"
    mainClass = "chromium.app.desktop.DesktopMain"
}

/** The launcher's JVM arguments for this version, with this machine's natives. */
val gameJvmArgs = repoRoot.dir("work/natives").asFile.let { natives ->
    listOf(
        "-Xms2G", "-Xmx4G", "-XX:+UseCompactObjectHeaders", "-XX:+UseZGC",
        "-XX:StackShadowPages=32",
        "--enable-native-access=ALL-UNNAMED",
        "--add-exports", "java.base/jdk.internal.misc=ALL-UNNAMED",
        "-Dorg.lwjgl.system.SharedLibraryExtractPath=${natives.resolve("lwjgl")}",
        "-Dio.netty.native.workdir=${natives.resolve("netty")}",
        "-Dminecraft.launcher.brand=chromium-dev",
    ) + if (System.getProperty("os.name").lowercase().startsWith("mac")) {
        listOf("-XstartOnFirstThread")
    } else emptyList()
}

/**
 * Runs the game offline in `gameDir`, the way the launcher would: this machine's natives, the
 * launcher's JVM arguments for this version (the version JSON's "jvm" and "default-user-jvm"
 * lists, minus other operating systems'), and the downloaded assets.
 */
fun JavaExec.runsGame(gameDir: File, username: Provider<String>, smoke: String?) {
    val assetsDir = repoRoot.dir("work/cache/assets").asFile
    val version = minecraftVersion
    val index = assetIndex
    classpath = sourceSets.main.get().runtimeClasspath + files(nativeJars)
    mainClass = "chromium.app.desktop.DesktopMain"
    workingDir = gameDir
    javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(25) }
    jvmArgs(gameJvmArgs)
    // `-Pchromium.browserStartup`: the browser build's start-up on the desktop, to try it with a
    // debugger: the data fixer built only when needed, and models loaded after the title.
    if (providers.gradleProperty("chromium.browserStartup").isPresent) {
        systemProperty("chromium.browserStartup", "true")
    }
    if (smoke != null) {
        systemProperty("chromium.smoke", smoke)
        // A backstop behind the smoke test's own watchdog.
        timeout = Duration.ofMinutes(15)
    }
    argumentProviders.add(CommandLineArgumentProvider {
        listOf(
            "--version", version,
            "--versionType", "chromium-dev",
            "--gameDir", gameDir.path,
            "--assetsDir", assetsDir.path,
            "--assetIndex", index.get(),
            "--accessToken", "0",
            "--username", username.get(),
        )
    })
    doFirst {
        gameDir.mkdirs()
        if (!assetsDir.resolve("indexes/${index.get()}.json").isFile) {
            throw GradleException("The game's assets aren't downloaded yet. Run: ./chromium assets")
        }
    }
}

tasks.named<JavaExec>("run") {
    description = "Runs the game on the desktop platform, offline, in run/."
    runsGame(repoRoot.dir("run").asFile, providers.gradleProperty("chromium.username").orElse("Dev"), null)
    // A name given here stands; without one, Edit Profile opens first and its saved name is used.
    if (providers.gradleProperty("chromium.username").isPresent) {
        systemProperty("chromium.fixedName", "true")
    }
    // `-Pchromium.sceneAgent=<port>`: remote control over a loopback port (SceneAgent), for scripted looks.
    providers.gradleProperty("chromium.sceneAgent").orNull?.let { systemProperty("chromium.sceneAgent", it) }
}

// How the screenshot-diff harness (tools/webbuild's ScreenshotDiff, `:app-web:screenshotDiff`)
// starts this game to render its reference images with Mojang's OpenGL backend. One line per
// token: `java <path>`, `jvm <argument>`, `classpath <entry>`, `main <class>`, `arg <argument>`;
// the harness adds the game directory, the player, the server and its remote-control port.
tasks.register("sceneLaunch") {
    group = "verification"
    description = "Writes build/scene-launch.txt: how the screenshot-diff harness starts the desktop game."
    val classpath = sourceSets.main.get().runtimeClasspath + files(nativeJars)
    val launcher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(25) }
    val output = layout.buildDirectory.file("scene-launch.txt")
    val jvm = gameJvmArgs
    val version = minecraftVersion
    val index = assetIndex
    val assetsDir = repoRoot.dir("work/cache/assets").asFile
    inputs.files(classpath)
    inputs.property("jvm", jvm)
    outputs.file(output)
    doLast {
        val lines = mutableListOf("java " + launcher.get().executablePath.asFile.path)
        jvm.forEach { lines.add("jvm $it") }
        classpath.files.forEach { lines.add("classpath " + it.path) }
        lines.add("main chromium.app.desktop.DesktopMain")
        listOf("--version", version, "--versionType", "chromium-dev", "--assetsDir", assetsDir.path,
            "--assetIndex", index.get(), "--accessToken", "0").forEach { lines.add("arg $it") }
        output.get().asFile.writeText(lines.joinToString("\n", postfix = "\n"))
    }
}

// ADR 0041: the game's dedicated server with the browser build's world generation changes on or
// off (-Pworldgen=on|off), in run/worldgen-<on|off>/ from server.properties' seed, typing
// tools/worldgen/script.txt into its console. tools/worldgen/compare.py compares the two worlds.
tasks.register<JavaExec>("worldgenServer") {
    group = "verification"
    description = "Runs the dedicated server with ADR 0041's world generation changes on or off (-Pworldgen=on|off)."
    val mode = providers.gradleProperty("worldgen").orElse("off")
    val serverDir = mode.map { repoRoot.dir("run/worldgen-$it").asFile }
    classpath = sourceSets.main.get().runtimeClasspath + files(nativeJars)
    mainClass = "chromium.app.desktop.smoke.WorldgenServer"
    javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(25) }
    jvmArgs(gameJvmArgs)
    systemProperty("chromium.worldgen", mode.get())
    systemProperty("chromium.worldgen.script", repoRoot.file("tools/worldgen/script.txt").asFile.path)
    // One background thread (-Pworldgen.threads=1): chunks generate in one order, so the features
    // one chunk places in its neighbours land the same way each run.
    providers.gradleProperty("worldgen.threads").orNull?.let { systemProperty("max.bg.threads", it) }
    if (providers.gradleProperty("worldgen.verify").isPresent) {
        systemProperty("chromium.worldgen.verify", "true")
    }
    val dir = serverDir.get()
    val properties = repoRoot.file("tools/worldgen/server.properties").asFile
    workingDir = dir
    args("--nogui", "--universe", dir.path)
    timeout = Duration.ofMinutes(20)
    doFirst {
        dir.deleteRecursively()
        dir.mkdirs()
        dir.resolve("eula.txt").writeText("eula=true\n")
        properties.copyTo(dir.resolve("server.properties"))
    }
}
