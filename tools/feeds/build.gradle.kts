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

// `./gradlew :tools:feeds:carParks` writes the copy of the car parks that the app has inside.
tasks.register<JavaExec>("carParks") {
    group = "application"
    description = "Asks the city council for its car parks and their rates, slowly."
    mainClass = "com.vxmad.transport.tools.feeds.CarParksKt"
    classpath = sourceSets.main.get().runtimeClasspath
    args(
        rootProject.file("core/network/src/main/resources/parking/car_parks.json").path,
        layout.buildDirectory.dir("car-parks").get().asFile.path,
    )
}

dependencies {
    implementation(project(":core:network"))
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
}
