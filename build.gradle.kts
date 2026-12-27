// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.detekt)
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
}

// One task checks every Kotlin file of the repository, build scripts included.
detekt {
    source.setFrom(
        fileTree(rootDir) {
            include("**/*.kt", "**/*.kts")
            exclude("**/build/**", "**/.*/**")
        },
    )
    config.setFrom("config/detekt/detekt.yml")
    buildUponDefaultConfig = true
}

dependencies {
    detektPlugins(libs.detekt.rules.ktlint)
    detektPlugins(project(":tools:detekt-rules"))
}

// Only Android modules have this task. This one adds the tests of the others, so that
// `./gradlew testDebugUnitTest` runs all of them. Add new JVM modules here.
tasks.register("testDebugUnitTest") {
    group = "verification"
    description = "Runs the unit tests of the modules that are not Android modules."
    dependsOn(
        ":core:common:test",
        ":core:network:test",
        ":server:emt-proxy:test",
        ":tools:detekt-rules:test",
        ":tools:feeds:test",
        ":tools:snapshots:test",
        gradle.includedBuild("build-logic").task(":test"),
    )
}
