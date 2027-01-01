plugins {
    kotlin("jvm") version "2.5.0"
    application
    id("com.gradleup.shadow") version "9.6.1"
}

val kiwi = "3.2.0"

dependencies {
    implementation("io.github.kiwiwhale.kiwi:kiwi-discord:$kiwi")
    testImplementation("io.github.kiwiwhale.kiwi:kiwi-test:$kiwi")
    // Restarts the bot after a build while developing. It does nothing in the jar.
    runtimeOnly("io.github.kiwiwhale.kiwi:kiwi-devtools:$kiwi")
}

kotlin {
    jvmToolchain(21)
}

application {
    mainClass.set("mybot.MyBotKt")
}

// Tests run on kiwi's own runner: `./gradlew test`, or one of them with `-Pfilter=ping`.
val kiwiTest = tasks.register<JavaExec>("kiwiTest") {
    group = "verification"
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("io.github.kiwiwhale.kiwi.check.Runner")
    args(sourceSets.test.get().output.classesDirs.asPath)
    providers.gradleProperty("filter").orNull?.let { args("--filter", it) }
}

// To use kotlin.test instead, add testImplementation(kotlin("test")) and replace these lines with useJUnitPlatform().
tasks.test {
    dependsOn(kiwiTest)
    enabled = false
}

// One jar with everything in it, for `java -jar`.
tasks.shadowJar {
    // Modules have service files of the same name: merge them, or all but one would be lost.
    duplicatesStrategy = DuplicatesStrategy.INCLUDE
    mergeServiceFiles()
    // Kotlin module files are merged too, by Shadow.
    filesNotMatching(listOf("META-INF/services/**", "META-INF/*.kotlin_module")) { duplicatesStrategy = DuplicatesStrategy.EXCLUDE }
    manifest.attributes("Enable-Native-Access" to "ALL-UNNAMED")
}

tasks.assemble {
    dependsOn(tasks.shadowJar)
}

tasks.named<JavaExec>("run") {
    // Starts sooner, at the price of top speed: for development only.
    jvmArgs("-XX:TieredStopAtLevel=1", "-XX:+UseSerialGC", "--enable-native-access=ALL-UNNAMED")
}
