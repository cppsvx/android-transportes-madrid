plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.vxmad.transport.feature.city"
}

dependencies {
    implementation(project(":transit:kit"))
}
