plugins {
    kotlin("jvm") version "2.5.0"
    application
}

val kiwi = "0.1.0"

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
