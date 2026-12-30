import com.glasspomo.convention.libs
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.glasspomo.convention.android.library")
            pluginManager.apply("com.glasspomo.convention.compose")
            pluginManager.apply("com.glasspomo.convention.koin")
            pluginManager.apply("com.glasspomo.convention.kotlinx.serialization")

            dependencies {
                "implementation"(libs.findLibrary("androidx-lifecycle-runtime-compose").get())
                "implementation"(libs.findLibrary("androidx-lifecycle-viewmodel-compose").get())
                "implementation"(libs.findLibrary("androidx-navigation-compose").get())
            }
        }
    }
}
