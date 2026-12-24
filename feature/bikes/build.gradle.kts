plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.vxmad.transport.feature.bikes"
}

dependencies {
    implementation(project(":transit:kit"))
}
