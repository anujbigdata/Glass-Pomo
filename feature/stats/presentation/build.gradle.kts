plugins {
    alias(libs.plugins.convention.android.feature)
}

android {
    namespace = "com.glasspomo.feature.stats.presentation"
}

dependencies {
    implementation(projects.feature.stats.domain)
    implementation(projects.core.domain)
    implementation(projects.core.presentation)
    implementation(projects.core.designSystem)
    implementation(libs.androidx.activity.compose)
}
