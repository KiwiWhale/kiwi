plugins {
    kotlin("jvm") version "2.5.0"
    application
    id("com.gradleup.shadow") version "9.6.1"
}

val kiwi = "2.0.0"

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
    filesNotMatching("META-INF/services/**") { duplicatesStrategy = DuplicatesStrategy.EXCLUDE }
    manifest.attributes("Enable-Native-Access" to "ALL-UNNAMED")
}

tasks.assemble {
    dependsOn(tasks.shadowJar)
}
