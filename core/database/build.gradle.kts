plugins {
    alias(libs.plugins.convention.android.library)
    alias(libs.plugins.convention.room)
    alias(libs.plugins.convention.koin)
}

android {
    namespace = "com.glasspomo.core.database"
}
