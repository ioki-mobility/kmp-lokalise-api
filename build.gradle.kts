plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.kotlinDokka)
    `maven-publish`
    signing
    alias(libs.plugins.nmcp)
    alias(libs.plugins.ktlint)
}

repositories {
    mavenCentral()
}

kotlin {
    jvmToolchain(17)
    jvm {
        testRuns.named("test") {
            executionTask.configure {
                useJUnitPlatform()
            }
        }
    }

    macosArm64()
    macosX64()
    linuxX64()
    mingwX64()

    sourceSets {
        commonMain.dependencies {
            implementation(libs.common.ktor.core)
            implementation(libs.common.ktor.contentNegotiation)
            implementation(libs.common.ktor.serialization)
            implementation(libs.common.ktor.logging)
            api(libs.common.result)
        }
        commonTest.dependencies {
            implementation(libs.common.test.kotlin)
            implementation(libs.common.test.ktorMock)
            implementation(libs.common.test.coroutines)
            implementation(libs.common.test.kotest)
        }
        jvmMain.dependencies {
            implementation(libs.jvm.ktor.client)
            implementation(libs.jvm.ktor.logging)
        }
        macosMain.dependencies {
            implementation(libs.macos.ktor.client)
        }
        linuxMain.dependencies {
            implementation(libs.linux.ktor.client)
        }
        mingwMain.dependencies {
            implementation(libs.mingw.ktor.client)
        }
    }
}

val dokkaJar = tasks.register<Jar>("dokkaJar") {
    dependsOn(tasks.dokkaGenerate)
    from(tasks.dokkaGeneratePublicationHtml.flatMap { it.outputDirectory })
    archiveClassifier.set("javadoc")
}

group = "com.ioki"
version = "0.4.0-SNAPSHOT"
publishing {
    publications {
        publications.withType<MavenPublication> {
            artifact(dokkaJar)
            artifactId = artifactId.replace("kmp-", "")

            pom {
                name.set("KMP Lokalise Api")
                description.set("Lokalise API v2 Kotlin Multiplatform client library")
                url.set("https://github.com/ioki-mobility/kmp-lokalise-api")

                licenses {
                    license {
                        name.set("MIT")
                        url.set("https://opensource.org/licenses/MIT")
                    }
                }
                organization {
                    name.set("ioki")
                    url.set("https://ioki.com")
                }
                developers {
                    developer {
                        name.set("Stefan 'StefMa' M.")
                        email.set("StefMaDev@outlook.com")
                        url.set("https://StefMa.guru")
                        organization.set("ioki")
                        organizationUrl.set("https://ioki.com")
                    }
                }
                scm {
                    url.set("https://github.com/ioki-mobility/kmp-lokalise-api")
                    connection.set("scm:git:git://github.com/ioki-mobility/kmp-lokalise-api.git")
                    developerConnection.set("scm:git:ssh://git@github.com/ioki-mobility/kmp-lokalise-api.git")
                }
            }
        }
    }

    repositories {
        maven("https://maven.pkg.github.com/ioki-mobility/kmp-lokalise-api") {
            name = "GitHubPackages"
            credentials {
                username = project.findProperty("githubPackagesUser") as? String
                password = project.findProperty("githubPackagesKey") as? String
            }
        }
        maven("https://central.sonatype.com/repository/maven-snapshots") {
            name = "SonatypeSnapshot"
            credentials {
                username = System.getenv("SONATYPE_USER")
                password = System.getenv("SONATYPE_PASSWORD")
            }
        }
    }
}

signing {
    val signingKey = System.getenv("GPG_SIGNING_KEY")
    val signingPassword = System.getenv("GPG_SIGNING_PASSWORD")
    isRequired = hasProperty("GPG_SIGNING_REQUIRED")
    if (isRequired) useInMemoryPgpKeys(signingKey, signingPassword)
    sign(publishing.publications)
}

// Workaround taken from here:
// https://github.com/gradle/gradle/issues/26091#issuecomment-1722947958
// Maybe fix can be found here:
// https://github.com/gradle/gradle/pull/26292
tasks.withType<AbstractPublishToMaven>().configureEach {
    val signingTasks = tasks.withType<Sign>()
    mustRunAfter(signingTasks)
}

nmcp {
    publishAllPublicationsToCentralPortal {
        username = providers.environmentVariable("SONATYPE_USER")
        password = providers.environmentVariable("SONATYPE_PASSWORD")
        publishingType = "USER_MANAGED"
    }
}
