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
    mainClass = "com.vxmad.transport.tools.feeds.MainKt"
}

// `./gradlew :tools:feeds:run` checks the real feeds and rewrites docs/DATA_SOURCES.md and docs/licenses.
tasks.named<JavaExec>("run") {
    args(rootDir.path)
}

dependencies {
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
}
