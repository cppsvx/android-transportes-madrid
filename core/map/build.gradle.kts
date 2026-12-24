plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.vxmad.transport.core.map"
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:designsystem"))

    testImplementation(libs.junit)
}
