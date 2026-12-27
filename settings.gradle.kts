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
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
    // The version catalog is not available here: keep this equal to `agp` in libs.versions.toml.
    id("com.android.settings") version "9.5.3"
}

// SDK levels shared by every Android module.
android {
    compileSdk {
        // Compose 1.13 needs 37.1 or later.
        version = release(37) { minorApiLevel = 1 }
    }
    minSdk = 26
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "TransporteMadrid"
include(":app")
include(":core:common")
include(":core:data")
include(":core:designsystem")
include(":core:feeds")
include(":core:map")
include(":core:network")
include(":feature:bikes")
include(":feature:bus")
include(":feature:cercanias")
include(":feature:city")
include(":feature:metro")
include(":feature:planner")
include(":feature:widgets")
include(":server:emt-proxy")
include(":tools:detekt-rules")
include(":tools:feeds")
include(":tools:snapshots")
include(":transit:kit")
