package app.hexavore.gradle

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

/**
 * `hexavore.jvm.library` : Kotlin/JVM pur (`:domain`, `:core:testing`). Sans plugin
 * Android, `android.*` n'est pas sur le chemin de compilation.
 */
class JvmLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.jvm")

            extensions.configure<KotlinJvmProjectExtension> {
                jvmToolchain(catalogVersion("jvmToolchain").toInt())
            }

            configureTestPlatform()
        }
    }
}
