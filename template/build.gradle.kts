plugins {
    kotlin("jvm") version "2.5.0"
    application
    id("com.gradleup.shadow") version "9.6.1"
}

val kiwi = "2.1.0"

dependencies {
    implementation("io.github.kiwiwhale.kiwi:kiwi-discord:$kiwi")
    testImplementation("io.github.kiwiwhale.kiwi:kiwi-test:$kiwi")
    testImplementation(kotlin("test"))
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

kotlin {
    jvmToolchain(21)
}

application {
    mainClass.set("mybot.MyBotKt")
}

tasks.test {
    useJUnitPlatform()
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
