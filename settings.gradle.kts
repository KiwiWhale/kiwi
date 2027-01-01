pluginManagement {
    repositories {
        gradlePluginPortal()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
    versionCatalogs {
        create("exposedLibs").from("org.jetbrains.exposed:exposed-version-catalog:1.6.2")
    }
}

rootProject.name = "kiwi"

include("kiwi-core", "kiwi-check", "kiwi-devtools", "kiwi-discord", "kiwi-data", "kiwi-exposed", "kiwi-lavalink", "kiwi-dashboard", "kiwi-test", "example")

// Voice calls libdave through the Foreign Function API, which needs Java 22 or newer.
if (JavaVersion.current() >= JavaVersion.VERSION_22) {
    include("kiwi-voice")
}
