import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/** A Compose + Hilt feature module wired to the shared core modules. */
class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("toonmaker.android.library")
            pluginManager.apply("toonmaker.android.compose")
            pluginManager.apply("toonmaker.hilt")
            dependencies {
                add("implementation", project(":core-ui"))
                add("implementation", project(":core-common"))
                add("implementation", libs.lib("androidx-lifecycle-runtime-compose"))
                add("implementation", libs.lib("androidx-lifecycle-viewmodel-compose"))
                add("implementation", libs.lib("androidx-hilt-navigation-compose"))
                add("implementation", libs.lib("androidx-navigation-compose"))
            }
        }
    }
}
