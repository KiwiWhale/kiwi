pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}

rootProject.name = "kiwi"

include("kiwi-core", "kiwi-discord", "kiwi-data", "kiwi-test", "example")

// Voice calls libdave through the Foreign Function API, which needs Java 22 or newer.
if (JavaVersion.current() >= JavaVersion.VERSION_22) {
    include("kiwi-voice")
}
