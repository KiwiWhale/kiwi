dependencies {
    api(project(":kiwi-core"))
    api(exposedLibs.core)
    api(exposedLibs.jdbc)
    api(exposedLibs.dao)
    api(exposedLibs.java.time)
    api(libs.hikari)
    testImplementation(libs.sqlite)
    testImplementation(libs.h2)
}
