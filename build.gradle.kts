import io.gitlab.arturbosch.detekt.Detekt
import io.gitlab.arturbosch.detekt.extensions.DetektExtension
import kotlinx.kover.gradle.plugin.dsl.KoverProjectExtension
import org.jlleitschuh.gradle.ktlint.KtlintExtension

plugins {
    base
    // Appliques par les conventions, mais declares ici : `apply false` les pose sur le
    // chemin du build racine, que detekt et ktlint utilisent. Sans eux, ktlint ne trouve
    // pas `BaseExtension`.
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.detekt)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.kover)
}

// L'analyse statique par cross-configuration : un plugin a appliquer module par module
// pourrait s'oublier en silence.
subprojects {
    apply(plugin = rootProject.libs.plugins.detekt.get().pluginId)
    apply(plugin = rootProject.libs.plugins.ktlint.get().pluginId)
    apply(plugin = rootProject.libs.plugins.kover.get().pluginId)

    // La couverture des tests JVM, en debug seulement.
    pluginManager.withPlugin("org.jetbrains.kotlin.jvm") { coverageVariant("jvm") }
    pluginManager.withPlugin("com.android.library") { coverageVariant("debug") }
    pluginManager.withPlugin("com.android.application") { coverageVariant("debug") }

    extensions.configure<DetektExtension> {
        buildUponDefaultConfig = true
        parallel = true
        // Le reglage commun, puis celui du module s'il existe (pas de filtre par chemin :
        // les globs de detekt butent sur Windows).
        config.setFrom(rootProject.files("config/detekt/detekt.yml") + moduleDetektConfig())
    }

    extensions.configure<KtlintExtension> {
        version.set(rootProject.libs.versions.ktlint.get())
        // Pas de formatage automatique silencieux pendant `check`.
        outputToConsole.set(true)
    }

    dependencies {
        add("detektPlugins", rootProject.libs.hexavore.detekt.rules)
    }

    tasks.withType<Detekt>().configureEach {
        jvmTarget = rootProject.libs.versions.jvmToolchain.get()

        // Tout `src`, pas seulement main et test : du code en src/debug echappait a
        // l'analyse.
        setSource(files("src"))
        include("**/*.kt", "**/*.kts")
        exclude("**/build/**")

        reports {
            html.required.set(true)
            sarif.required.set(true)
            xml.required.set(false)
            md.required.set(false)
            txt.required.set(false)
        }
    }
}

/** Les réglages detekt d'un module, s'il en a. */
fun Project.moduleDetektConfig(): ConfigurableFileCollection {
    val overlay =
        when (path) {
            ":domain" -> "config/detekt/detekt-domain.yml"
            ":core:designsystem" -> "config/detekt/detekt-designsystem.yml"
            ":core:testing" -> "config/detekt/detekt-testing.yml"
            else -> null
        }
    return rootProject.files(listOfNotNull(overlay))
}

/** La variante de couverture `hexavore`, nourrie par une seule source de tests. */
fun Project.coverageVariant(source: String) {
    extensions.configure<KoverProjectExtension> {
        currentProject { createVariant("hexavore") { add(source) } }
    }
}

// Le rapport commun : `./gradlew :koverHtmlReportHexavore`. Ni les faux de `:core:testing`
// ni l'import CIQUAL n'entrent dans un APK.
dependencies {
    subprojects
        .filter { it.buildFile.exists() && it.path !in setOf(":core:testing", ":tooling:ciqual-import") }
        .forEach { kover(project(it.path)) }
}

kover {
    currentProject { createVariant("hexavore") {} }
    reports {
        filters {
            excludes {
                androidGeneratedClasses()
                // Le code genere, le cablage Hilt, et la galerie de debug.
                classes(
                    "app.hexavore.di.*",
                    "app.hexavore.*.di.*",
                    "app.hexavore.gallery.*",
                    "*_Factory",
                    "*_Factory\$*",
                    "*_MembersInjector",
                    "*_HiltModules*",
                    "*Hilt_*",
                    "hilt_aggregated_deps.*",
                    "dagger.*",
                    "*_Impl",
                    "*_Impl\$*",
                    "*ComposableSingletons*",
                )
                annotatedBy("androidx.compose.ui.tooling.preview.Preview")
            }
        }
        // Le plancher de l'ensemble, un peu sous l'atteint ; celui du domaine est dans son
        // script.
        variant("hexavore") {
            verify {
                rule { minBound(42) }
            }
        }
    }
}

// build-logic est un build inclus : sans ces liens, sa verification ne tournerait jamais.
tasks.named("check") {
    dependsOn(":koverVerifyHexavore")
    dependsOn(gradle.includedBuild("build-logic").task(":detekt-rules:check"))
    dependsOn(gradle.includedBuild("build-logic").task(":pitest-kotlin:check"))
    dependsOn(gradle.includedBuild("build-logic").task(":convention:check"))
}
