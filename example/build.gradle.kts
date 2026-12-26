import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

plugins {
    application
}

val voice = findProject(":kiwi-voice") != null

dependencies {
    implementation(project(":kiwi-discord"))
    implementation(project(":kiwi-data"))
    runtimeOnly(libs.sqlite)
    testImplementation(project(":kiwi-test"))
}

// The voice commands are only built when kiwi-voice is, on Java 22 or newer.
if (voice) {
    dependencies {
        implementation(project(":kiwi-voice"))
    }
    extensions.configure<KotlinJvmProjectExtension> {
        sourceSets.named("main") { kotlin.srcDir("src/voice/kotlin") }
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_22)
            freeCompilerArgs.set(listOf("-Xjdk-release=22"))
        }
    }
    tasks.withType<JavaCompile>().configureEach {
        options.release.set(22)
    }
}

application {
    mainClass.set("example.ExampleBotKt")
    if (voice) applicationDefaultJvmArgs = listOf("--enable-native-access=ALL-UNNAMED")
}

tasks.named<JavaExec>("run") {
    workingDir = rootDir
}
