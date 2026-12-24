plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.vxmad.transport.feature.cercanias"
}

dependencies {
    implementation(project(":transit:kit"))

    implementation(platform(libs.koin.bom))
    implementation(libs.koin.core)

    testImplementation(libs.junit)
}
