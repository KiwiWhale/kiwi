plugins {
    application
}

dependencies {
    implementation(project(":kiwi-discord"))
    testImplementation(project(":kiwi-test"))
}

application {
    mainClass.set("example.ExampleBotKt")
}

tasks.named<JavaExec>("run") {
    workingDir = rootDir
}
