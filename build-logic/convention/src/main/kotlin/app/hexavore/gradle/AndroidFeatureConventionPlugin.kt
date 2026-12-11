package app.hexavore.gradle

import com.android.build.gradle.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.project

/**
 * `hexavore.android.feature` : domaine, design system, Compose, cycle de vie, Hilt. Aucun
 * adaptateur : un `:feature` ne voit que des cas d'usage.
 */
class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("hexavore.android.library.compose")
            pluginManager.apply("hexavore.android.hilt")
            // Les routes sont des data class @Serializable.
            pluginManager.apply("org.jetbrains.kotlin.plugin.serialization")

            dependencies {
                "implementation"(project(":domain"))
                "implementation"(project(":core:designsystem"))
                // La memoire d'une saisie a travers la mort du processus.
                "implementation"(project(":core:ui"))

                "implementation"(platform(catalogPlatform("androidx-compose-bom")))
                "implementation"(catalogLibrary("androidx-compose-material3"))
                "implementation"(catalogLibrary("androidx-compose-material-icons-core"))
                "implementation"(catalogLibrary("androidx-compose-ui"))
                "implementation"(catalogLibrary("androidx-compose-ui-tooling-preview"))
                "implementation"(catalogLibrary("androidx-lifecycle-runtime-compose"))
                "implementation"(catalogLibrary("androidx-lifecycle-viewmodel-compose"))
                "implementation"(catalogLibrary("androidx-hilt-navigation-compose"))
                "implementation"(catalogLibrary("androidx-navigation-compose"))
                // Explicite : c'est notre code qui porte @Serializable.
                "implementation"(catalogLibrary("kotlinx-serialization-core"))

                "debugImplementation"(catalogLibrary("androidx-compose-ui-tooling"))

                // Les faux des ports, premieres implementations.
                "testImplementation"(project(":core:testing"))
                "testImplementation"(catalogLibrary("junit-jupiter"))
                "testImplementation"(catalogLibrary("kotlinx-coroutines-test"))
                "testRuntimeOnly"(catalogLibrary("junit-platform-launcher"))

                // Les tests d'ecrans : Compose sous Robolectric, en JUnit 4 par le moteur
                // vintage. Le manifeste de test declare l'activite qui les accueille.
                "testImplementation"(project(":core:ui-testing"))
                "testImplementation"(catalogLibrary("robolectric"))
                "testImplementation"(catalogLibrary("androidx-test-core"))
                "testImplementation"(catalogLibrary("androidx-compose-ui-test-manifest"))
                "testRuntimeOnly"(catalogLibrary("junit-vintage-engine"))
            }

            // Robolectric lit les ressources de l'ecran : chaines, dimensions, polices.
            extensions.configure<LibraryExtension> {
                testOptions.unitTests.isIncludeAndroidResources = true
            }
        }
    }
}
