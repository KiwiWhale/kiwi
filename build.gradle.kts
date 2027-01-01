import com.vanniktech.maven.publish.MavenPublishBaseExtension
import org.jetbrains.dokka.gradle.DokkaExtension
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension
import org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation

plugins {
    base
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.maven.publish) apply false
    alias(libs.plugins.shadow) apply false
    alias(libs.plugins.dokka)
}

allprojects {
    group = "io.github.kiwiwhale.kiwi"
    version = "3.3.0"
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

    // Tests run on kiwi-check, kiwi's own library.
    val example = name == "example"
    dependencies {
        if (project.name != "kiwi-check") "testImplementation"(project(":kiwi-check"))
    }

    val testSources = extensions.getByType<SourceSetContainer>().named("test")
    val kiwiTest = tasks.register<JavaExec>("kiwiTest") {
        group = "verification"
        description = "Runs the tests written with kiwi-check."
        val tests = testSources.get()
        classpath = tests.runtimeClasspath
        mainClass.set("io.github.kiwiwhale.kiwi.check.Runner")
        args(tests.output.classesDirs.asPath)
        if (!example) args("--quiet")
        providers.gradleProperty("filter").orNull?.let { args("--filter", it) }
        // The SQLite driver loads a native library.
        jvmArgs("--enable-native-access=ALL-UNNAMED")
        onlyIf { !tests.output.classesDirs.asFileTree.isEmpty }
    }

    tasks.withType<Test>().configureEach {
        dependsOn(kiwiTest)
        // Nothing here is for JUnit to find.
        enabled = false
    }

    if (name != "example") {
        apply(plugin = "org.jetbrains.dokka")

        extensions.configure<DokkaExtension> {
            dokkaSourceSets.configureEach {
                sourceLink {
                    localDirectory.set(projectDir.resolve("src"))
                    remoteUrl("https://github.com/KiwiWhale/kiwi/tree/main/${project.name}/src")
                    remoteLineSuffix.set("#L")
                }
            }
        }

        // `check` compares the public API with api/*.api. After adding to it: ./gradlew updateKotlinAbi
        extensions.configure<KotlinJvmProjectExtension> {
            @OptIn(ExperimentalAbiValidation::class)
            abiValidation()
        }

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

// `./gradlew dokkaGenerate` writes the API reference of every module to build/dokka/html.
dokka {
    moduleName.set("kiwi")
}

dependencies {
    subprojects.filter { it.name != "example" }.forEach { add("dokka", project(it.path)) }
}
