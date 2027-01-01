dependencies {
    api(project(":kiwi-discord"))
    api(project(":kiwi-check"))
    testImplementation(project(":kiwi-data"))
    testImplementation(libs.sqlite)
}
