pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        exclusiveContent {
            forRepository {
                maven {
                    name = "LiquidDroidLocal"
                    url = file("vendor/liquiddroid/maven").toURI()
                }
            }
            filter {
                includeModule("dev.liquiddroid", "compose")
                includeModule("dev.liquiddroid", "liquid")
                listOf("core", "glass", "icons", "ui", "preference", "scaffold").forEach { part ->
                    includeModule("io.github.neoruaa.glasmio", "glasmio-$part")
                }
            }
        }
        google()
        mavenCentral()
    }
}

rootProject.name = "GlassPomo"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")
include(":app")
include(":core:domain")
include(":core:database")
include(":core:data")
include(":core:presentation")
include(":core:design-system")
include(":feature:stopwatch:domain")
include(":feature:stopwatch:data")
include(":feature:stopwatch:presentation")
include(":feature:stats:domain")
include(":feature:stats:data")
include(":feature:stats:presentation")
