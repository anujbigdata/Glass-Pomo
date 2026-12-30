plugins {
    alias(libs.plugins.convention.android.library)
    alias(libs.plugins.convention.koin)
}

android {
    namespace = "com.glasspomo.feature.stats.data"
}

dependencies {
    implementation(projects.feature.stats.domain)
    implementation(projects.core.domain)
    implementation(projects.core.data)
}
