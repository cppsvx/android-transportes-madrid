plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.vxmad.transport.core.data"
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:network"))
}
