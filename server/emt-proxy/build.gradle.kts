import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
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
    mainClass = "com.vxmad.transport.server.emtproxy.MainKt"
    // A client that sends its request too slowly, in seconds, must not keep a thread.
    applicationDefaultJvmArgs = listOf("-Dsun.net.httpserver.maxReqTime=10", "-Dsun.net.httpserver.maxRspTime=30")
}

dependencies {
    // Its answer is a model of the app.
    implementation(project(":core:network"))
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
}
