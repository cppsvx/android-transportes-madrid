plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.vxmad.transport.feature.planner"
}

dependencies {
    implementation(project(":transit:kit"))
}
