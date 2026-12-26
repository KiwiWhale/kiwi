import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

plugins {
    alias(libs.plugins.kotlin.jvm) apply false
}

allprojects {
    group = "io.github.kiwiwhale.kiwi"
    version = "0.1.0"

    // Everything that gets built lands in target/ at the root, one folder per module.
    val target = rootProject.layout.projectDirectory.dir("target")
    layout.buildDirectory.set(if (this == rootProject) target else target.dir(name))
}

subprojects {
    apply(plugin = "org.jetbrains.kotlin.jvm")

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
    }

    if (name != "example") {
        apply(plugin = "maven-publish")

        extensions.configure<JavaPluginExtension> {
            withSourcesJar()
        }

        extensions.configure<PublishingExtension> {
            publications {
                create<MavenPublication>("library") {
                    from(components["java"])
                    pom {
                        name.set(project.name)
                        description.set("Discord bots, made simple.")
                        url.set("https://github.com/KiwiWhale/kiwi")
                        licenses {
                            license {
                                name.set("Apache-2.0")
                                url.set("https://www.apache.org/licenses/LICENSE-2.0")
                            }
                        }
                    }
                }
            }
        }
    }
}
