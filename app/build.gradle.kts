plugins {
    alias(libs.plugins.convention.android.application)
    alias(libs.plugins.convention.compose)
    alias(libs.plugins.convention.koin)
    alias(libs.plugins.convention.kotlinx.serialization)
}

android {
    namespace = "com.glasspomo.app"

    defaultConfig {
        applicationId = "com.glasspomo.app"
        versionCode = 1
        versionName = "1.0.0"

        ndk {
            // The Samsung Galaxy S24 FE is arm64-v8a.
            abiFilters += "arm64-v8a"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    packaging {
        jniLibs {
            // Glass Pomo uses Compose + Glasmio only, never the standalone Rune SurfaceView renderer.
            excludes += "lib/*/libliquiddroid_glass.so"
            // Deflate remaining small native binaries in the APK.
            useLegacyPackaging = true
        }
    }
}

dependencies {
    implementation(projects.core.domain)
    implementation(projects.core.database)
    implementation(projects.core.data)
    implementation(projects.core.presentation)
    implementation(projects.core.designSystem)

    implementation(projects.feature.stopwatch.domain)
    implementation(projects.feature.stopwatch.data)
    implementation(projects.feature.stopwatch.presentation)

    implementation(projects.feature.stats.domain)
    implementation(projects.feature.stats.data)
    implementation(projects.feature.stats.presentation)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)
}
