plugins {
    alias(libs.plugins.convention.android.library)
    alias(libs.plugins.convention.compose)
}

android {
    namespace = "com.glasspomo.core.designsystem"
}

dependencies {
    api(libs.bundles.liquiddroid)
    implementation(libs.androidx.core.ktx)
}
