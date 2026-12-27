import com.vanniktech.maven.publish.MavenPublishBaseExtension
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

plugins {
    base
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.maven.publish) apply false
    alias(libs.plugins.shadow) apply false
}

allprojects {
    group = "io.github.kiwiwhale.kiwi"
    version = "2.1.0"
}

// target/ holds the built jars and nothing else.
val jars = layout.projectDirectory.dir("target")

tasks.named<Delete>("clean") {
    delete(jars)
}

subprojects {
    apply(plugin = "org.jetbrains.kotlin.jvm")

    layout.buildDirectory.set(rootProject.layout.buildDirectory.dir(name))

    tasks.named<Jar>("jar") {
        destinationDirectory.set(jars)
        manifest.attributes("Implementation-Version" to project.version)
    }

    extensions.configure<KotlinJvmProjectExtension> {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
            freeCompilerArgs.add("-Xjdk-release=21")
        }
    }

    tasks.withType<JavaCompile>().configureEach {
        options.release.set(21)
    }

    dependencies {
        "testImplementation"(kotlin("test"))
        "testRuntimeOnly"("org.junit.platform:junit-platform-launcher")
    }

    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
        // The SQLite driver loads a native library.
        jvmArgs("--enable-native-access=ALL-UNNAMED")
        // The whole stack trace, so that a failure can be told from the console.
        testLogging.exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }

    if (name != "example") {
        apply(plugin = "com.vanniktech.maven.publish")

        extensions.configure<MavenPublishBaseExtension> {
            publishToMavenCentral()

            // Signing needs a key, so a plain build or publishToMavenLocal works without one.
            val signingKeys = listOf("signingInMemoryKey", "signing.keyId")
            if (signingKeys.any { providers.gradleProperty(it).isPresent }) {
                signAllPublications()
            }

            pom {
                name.set(project.name)
                description.set("Discord bots, made simple.")
                inceptionYear.set("2026")
                url.set("https://github.com/KiwiWhale/kiwi")
                licenses {
                    license {
                        name.set("Apache-2.0")
                        url.set("https://www.apache.org/licenses/LICENSE-2.0")
                        distribution.set("repo")
                    }
                }
                developers {
                    developer {
                        id.set("mrjimin")
                        name.set("mrjimin")
                        url.set("https://github.com/mrjimin")
                    }
                }
                scm {
                    url.set("https://github.com/KiwiWhale/kiwi")
                    connection.set("scm:git:git://github.com/KiwiWhale/kiwi.git")
                    developerConnection.set("scm:git:ssh://git@github.com/KiwiWhale/kiwi.git")
                }
            }
        }
    }
}
