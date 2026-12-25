import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}

// It is pure Kotlin because the phone and the publisher of the snapshots (:tools:snapshots) both use it.
dependencies {
    api(project(":core:common"))
    api(project(":core:network"))
    // Only the annotations of the tables, without Android.
    api(libs.androidx.room.common)
}
