plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.vxmad.transport.feature.bus"
}

dependencies {
    implementation(project(":transit:kit"))
}
