plugins {
    alias(libs.plugins.convention.android.feature)
}

android {
    namespace = "com.glasspomo.feature.stopwatch.presentation"
}

dependencies {
    implementation(projects.feature.stopwatch.domain)
    implementation(projects.core.domain)
    implementation(projects.core.presentation)
    implementation(projects.core.designSystem)
}
