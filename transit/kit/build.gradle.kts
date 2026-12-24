plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.vxmad.transport.transit.kit"
}

// Only :core:* modules are allowed here (docs/DECISIONS.md, D3).
dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:data"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:map"))

    testImplementation(libs.junit)
}
