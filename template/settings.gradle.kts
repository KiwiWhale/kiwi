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
        // mavenLocal() // until kiwi 1.0.0 is on Maven Central
        mavenCentral()
    }
}

rootProject.name = "my-bot"
