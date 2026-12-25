plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.vxmad.transport.core.designsystem"

    buildFeatures {
        compose = true
    }
}

// `api`: modules that use the theme also need Material 3 and previews.
dependencies {
    api(platform(libs.androidx.compose.bom))
    api(libs.androidx.compose.material3)
    api(libs.androidx.compose.ui.tooling.preview)
    // Reaches every module that uses this one, so that all of them can render previews.
    debugRuntimeOnly(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
}
