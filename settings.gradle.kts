rootProject.name = "eaglercraft"

pluginManagement {
    repositories {
        // Google's mirror of Maven Central first: Central turns CI runners away now and then (429).
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        // ViaVersion, ViaBackwards and ViaRewind, and nothing else.
        maven("https://repo.viaversion.com") {
            content { includeGroup("com.viaversion") }
        }
    }
}

// Every module and what it may depend on is listed in gradle/module-boundaries.txt;
// `./gradlew checkModuleBoundaries` (part of `check`) fails on anything else.

// Tools: the build CLI and its helpers. Run on a normal JVM, never shipped.
include(":tools:build")
include(":tools:survey")
include(":tools:copycheck")
include(":tools:webbuild")
include(":tools:teavm-patches")
include(":tools:shaders")
include(":tools:sprites")
include(":tools:wsbridge")

// The platform layer (ARCHITECTURE.md, layer 1).
include(":platform-api")
include(":platform-desktop")
include(":platform-web")
// The JDK pieces TeaVM lacks, for the browser build.
include(":web-classlib")

// The game: the patched vendor tree from work/client plus the Eaglercraft code it calls.
include(":client")

// The terrain mesher: no game types, so it also compiles alone for the page's workers.
include(":mesher")

// Graphics backends under the game's GpuDevice API (the desktop keeps Mojang's own).
include(":render-webgl2")

// The network transport under the game's Netty pipeline (WebSocket, the Eagler handshake).
include(":net")
// The Via stack in the client: talks to servers of other versions (ADR 0017).
include(":via")

// Entry points: one game, one platform each.
include(":app-desktop")
include(":app-web")
