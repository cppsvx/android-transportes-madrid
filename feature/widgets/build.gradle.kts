plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.vxmad.transport.feature.widgets"
}

dependencies {
    implementation(project(":transit:kit"))
}
