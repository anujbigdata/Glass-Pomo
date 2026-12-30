plugins {
    alias(libs.plugins.convention.domain.module)
    alias(libs.plugins.convention.kotlinx.serialization)
}

dependencies {
    implementation(projects.core.domain)
}
