import org.jetbrains.kotlin.gradle.dsl.JvmDefaultMode

plugins {
    kotlin("jvm") version "2.5.0"
    id("org.jetbrains.intellij.platform") version "2.20.1"
}

group = "io.github.kiwiwhale.kiwi"
version = "1.0.0"

repositories {
    mavenCentral()
    intellijPlatform { defaultRepositories() }
}

dependencies {
    intellijPlatform {
        intellijIdea("2026.3")
        bundledPlugin("com.intellij.java")
        bundledPlugin("com.intellij.gradle")
        bundledPlugin("com.intellij.properties")
        bundledPlugin("org.jetbrains.kotlin")
    }
}

kotlin {
    jvmToolchain(25)
    // Without this the compiler repeats the platform's default methods in every implementation.
    compilerOptions { jvmDefault = JvmDefaultMode.NO_COMPATIBILITY }
}

intellijPlatform {
    // There is no settings page to index, and indexing starts a whole IDE.
    buildSearchableOptions = false
    pluginConfiguration {
        ideaVersion {
            sinceBuild = "263"
            untilBuild = provider { null }
        }
    }
    // Only needed for the Marketplace. The values come from the environment, never from a file here.
    signing {
        certificateChain = providers.environmentVariable("CERTIFICATE_CHAIN")
        privateKey = providers.environmentVariable("PRIVATE_KEY")
        password = providers.environmentVariable("PRIVATE_KEY_PASSWORD")
    }
    publishing {
        token = providers.environmentVariable("PUBLISH_TOKEN")
    }
    pluginVerification {
        ides { current() }
    }
}

// The bot the "New Kiwi Bot" action writes is the template of the repository.
val template = tasks.register<Zip>("template") {
    from("../template") {
        exclude("build/", ".gradle/", ".kotlin/", ".idea/", ".env", "kiwi.properties", "data/")
    }
    archiveFileName = "template.zip"
    destinationDirectory = layout.buildDirectory.dir("template")
}

tasks.buildPlugin {
    // Built files of the repository are in its target/.
    destinationDirectory = layout.projectDirectory.dir("../target")
    doLast { println("Plugin zip: ${outputs.files.singleFile}") }
}

tasks.processResources {
    from(template)
}
