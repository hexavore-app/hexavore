package app.hexavore.gradle

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/**
 * `hexavore.android.hilt` : plugin, KSP, bibliotheque et compilateur ensemble. Un oubli
 * compile et echoue a l'execution.
 */
class HiltConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.google.devtools.ksp")
            pluginManager.apply("com.google.dagger.hilt.android")

            dependencies {
                "implementation"(catalogLibrary("hilt-android"))
                "ksp"(catalogLibrary("hilt-compiler"))
            }
        }
    }
}
