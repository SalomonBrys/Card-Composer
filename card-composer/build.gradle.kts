plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.plugin.compose)
    alias(libs.plugins.compose.multiplatform)
    `maven-publish`
}

group = "fr.sb.card-composition"
version = "1.4.0"

kotlin {
    jvm()
    jvmToolchain(17)

    explicitApi()

    sourceSets {
        commonMain.dependencies {
            // Types of these libraries are part of the public API
            api(libs.compose.runtime)
            api(libs.compose.foundation)
            api(libs.compose.ui)
            implementation(libs.compose.material3)
            implementation(libs.compose.materialIcons)
            implementation(libs.compose.components.resources)
        }
        jvmMain.dependencies {
            implementation(libs.kotlinx.coroutines.swing)
            implementation(libs.pdfBox)
        }
        jvmTest.dependencies {
            implementation(kotlin("test"))
            implementation(compose.desktop.currentOs)
        }
    }
}

publishing {
    publications.withType<MavenPublication>().configureEach {
        pom {
            name = "Card Composer"
            description = "Create and print board game cards with Compose Desktop"
            url = "https://github.com/salomonbrys/Card-Composer"
            licenses {
                license {
                    name = "MIT"
                    url = "https://opensource.org/licenses/MIT"
                }
            }
        }
    }
    repositories {
        maven {
            name = "GitHubPackages"
            url = uri("https://maven.pkg.github.com/salomonbrys/card-composer")
            credentials {
                username = project.findProperty("gpr.user") as String? ?: System.getenv("GITHUB_ACTOR")
                password = project.findProperty("gpr.key") as String? ?: System.getenv("GITHUB_TOKEN")
            }
        }
    }

}

// Used by the release workflow
tasks.register("printVersion") {
    val version = project.version.toString()
    doLast { println(version) }
}
