package app.hexavore.gradle

import com.android.build.api.dsl.CommonExtension
import org.gradle.api.GradleException
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.artifacts.MinimalExternalModuleDependency
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

/**
 * Le catalogue de versions, lu par l'extension : les accesseurs `libs.*` n'existent que
 * dans les scripts.
 */
private val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

/** Une version du catalogue ; un alias inconnu echoue en se nommant. */
internal fun Project.catalogVersion(alias: String): String = libs
    .findVersion(alias)
    .orElseThrow { GradleException("Version '$alias' absente de gradle/libs.versions.toml.") }
    .requiredVersion

/** Une bibliotheque du catalogue, pour les dependances qu'une convention apporte. */
internal fun Project.catalogLibrary(alias: String): Provider<MinimalExternalModuleDependency> = libs
    .findLibrary(alias)
    .orElseThrow { GradleException("Bibliotheque '$alias' absente de gradle/libs.versions.toml.") }

/** Les coordonnees d'un BOM pour `platform()`, resolues ici (hors DSL des scripts). */
internal fun Project.catalogPlatform(alias: String): String = catalogLibrary(alias).get().let {
    "${it.module.group}:${it.module.name}:${it.versionConstraint.requiredVersion}"
}

/** Ce que tout module Android partage. */
internal fun Project.configureAndroidCommon(extension: CommonExtension<*, *, *, *, *, *>) {
    val jvm = catalogVersion("jvmToolchain")

    extension.apply {
        compileSdk = catalogVersion("compileSdk").toInt()

        defaultConfig {
            minSdk = catalogVersion("minSdk").toInt()
        }

        compileOptions {
            sourceCompatibility = JavaVersion.toVersion(jvm)
            targetCompatibility = JavaVersion.toVersion(jvm)

            // Le désucrage, pour tout module : `java.time` de l'API 26 s'arrête à Java 8.
            // `LocalTime.ofInstant` compile et plante sous Android 11, et `NewApi` ne
            // regarde pas `:domain`.
            isCoreLibraryDesugaringEnabled = true
        }
    }

    dependencies {
        add("coreLibraryDesugaring", catalogLibrary("desugar-jdk-libs"))
    }

    // Sur la tache : la meme ligne vaut pour Android et pour la JVM.
    tasks.withType<KotlinCompile>().configureEach {
        compilerOptions.jvmTarget.set(JvmTarget.fromTarget(jvm))
    }
}

/** JUnit 5. `:core:database` y ajoute le moteur vintage pour `MigrationTestHelper`. */
internal fun Project.configureTestPlatform() {
    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
    }
}
