plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.vxmad.transport.transit.kit"

    buildFeatures {
        compose = true
    }
    testOptions {
        // For Robolectric.
        unitTests.isIncludeAndroidResources = true
    }
}

// Only :core:* modules are allowed here (docs/DECISIONS.md, D3).
dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:data"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:feeds"))
    implementation(project(":core:map"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.koin.bom))
    implementation(libs.koin.androidx.compose)

    // For the tests that start from what a server answers.
    testImplementation(project(":core:network"))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
