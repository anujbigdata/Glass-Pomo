plugins {
    alias(libs.plugins.convention.android.library)
    alias(libs.plugins.convention.koin)
}

android {
    namespace = "com.glasspomo.feature.stopwatch.data"
}

dependencies {
    implementation(projects.feature.stopwatch.domain)
    implementation(projects.core.domain)
    implementation(projects.core.data)
    implementation(libs.androidx.datastore.preferences)
}
