import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    application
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

application {
    mainClass = "com.vxmad.transport.tools.snapshots.MainKt"
}

// `./gradlew :tools:snapshots:run` leaves the files to publish in build/snapshots.
tasks.named<JavaExec>("run") {
    args(layout.buildDirectory.dir("snapshots").get().asFile.path)
}

dependencies {
    api(project(":core:feeds"))

    implementation(libs.sqlite.jdbc)

    testImplementation(libs.junit)
}
