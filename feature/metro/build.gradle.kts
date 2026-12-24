plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.vxmad.transport.feature.metro"
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":transit:kit"))

    implementation(platform(libs.koin.bom))
    implementation(libs.koin.core)

    testImplementation(libs.junit)
}
