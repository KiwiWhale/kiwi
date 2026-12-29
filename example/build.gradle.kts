import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

plugins {
    application
    alias(libs.plugins.shadow)
}

val voice = findProject(":kiwi-voice") != null

dependencies {
    implementation(project(":kiwi-discord"))
    implementation(project(":kiwi-data"))
    runtimeOnly(libs.sqlite)
    // Restarts the bot after a build: `./gradlew -t classes` in another terminal.
    runtimeOnly(project(":kiwi-devtools"))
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
    // Starts sooner, at the price of top speed: for development only.
    jvmArgs("-XX:TieredStopAtLevel=1", "-XX:+UseSerialGC", "--enable-native-access=ALL-UNNAMED")
}

// One jar with everything in it, for `java -jar`.
tasks.shadowJar {
    destinationDirectory.set(rootProject.layout.projectDirectory.dir("target"))
    // Modules have service files of the same name: merge them, or all but one would be lost.
    duplicatesStrategy = DuplicatesStrategy.INCLUDE
    mergeServiceFiles()
    // Kotlin module files are merged too, by Shadow.
    filesNotMatching(listOf("META-INF/services/**", "META-INF/*.kotlin_module")) { duplicatesStrategy = DuplicatesStrategy.EXCLUDE }
    manifest.attributes("Implementation-Version" to project.version, "Enable-Native-Access" to "ALL-UNNAMED")
}

tasks.assemble {
    dependsOn(tasks.shadowJar)
}
