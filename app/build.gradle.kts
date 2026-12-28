import com.android.build.api.variant.BuildConfigField

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    id("transport.build-hygiene")
}

// Keys copied from secrets.properties to BuildConfig, by name. See secrets.properties.example.
val buildConfigKeys = emptyList<String>()

// It is public: the key of EMT is only in the proxy.
val emtProxyUrl = providers.gradleProperty("emtProxyUrl").get().also {
    require(it.isEmpty() || it.startsWith("https://")) { "emtProxyUrl must start with https://" }
}

android {
    namespace = "com.vxmad.transport"

    defaultConfig {
        applicationId = "com.vxmad.transport"
        targetSdk = 37
        buildConfigField("String", "EMT_PROXY_URL", "\"$emtProxyUrl\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
    lint {
        // The texts are in all the modules.
        checkDependencies = true
        error += listOf("HardcodedText", "MissingTranslation", "ExtraTranslation")
    }
    testOptions {
        // For Robolectric.
        unitTests.isIncludeAndroidResources = true
    }
}

androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            output.versionCode.set(buildHygiene.appVersion.map { it.code })
            output.versionName.set(buildHygiene.appVersion.map { it.name })
        }
        buildConfigKeys.forEach { key ->
            variant.buildConfigFields?.put(
                key,
                buildHygiene.keyLiteral(variant.buildType.orEmpty(), key).map { BuildConfigField("String", it, null) },
            )
        }
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:data"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:map"))
    implementation(project(":core:network"))
    implementation(project(":feature:bikes"))
    implementation(project(":feature:bus"))
    implementation(project(":feature:cercanias"))
    implementation(project(":feature:city"))
    implementation(project(":feature:metro"))
    implementation(project(":feature:planner"))
    implementation(project(":feature:widgets"))
    implementation(project(":transit:kit"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.work.runtime)
    implementation(platform(libs.koin.bom))
    implementation(libs.koin.android)
    implementation(libs.koin.androidx.compose)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    androidTestImplementation(libs.accessibility.test.framework)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
