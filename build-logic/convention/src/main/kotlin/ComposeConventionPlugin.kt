import com.glasspomo.convention.configureAndroidCompose
import com.android.build.api.dsl.CommonExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.findByType

class ComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.plugin.compose")

            val androidExtension = extensions.findByType<CommonExtension>()
                ?: error("ComposeConventionPlugin requires an Android plugin to be applied first")
            configureAndroidCompose(androidExtension)
        }
    }
}
