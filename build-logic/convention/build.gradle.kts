plugins {
    `kotlin-dsl`
    alias(libs.plugins.ktlint)
}

group = "app.hexavore.buildlogic"
version = libs.versions.buildLogic.get()

kotlin {
    jvmToolchain(
        libs.versions.jvmToolchain
            .get()
            .toInt(),
    )
}

ktlint {
    version.set(libs.versions.ktlint.get())
}

dependencies {
    // `compileOnly` : ces plugins sont deja sur le chemin du build racine ; les embarquer
    // en ferait un second exemplaire, et des erreurs de type obscures.
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
    compileOnly(libs.kotlin.compose.gradlePlugin)
    compileOnly(libs.ksp.gradlePlugin)
    compileOnly(libs.hilt.gradlePlugin)

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
}

// Des classes, pas des scripts precompiles : un script precompile exigerait AGP en
// `implementation`.
gradlePlugin {
    plugins {
        register("jvmLibrary") {
            id = "hexavore.jvm.library"
            implementationClass = "app.hexavore.gradle.JvmLibraryConventionPlugin"
        }
        register("androidLibrary") {
            id = "hexavore.android.library"
            implementationClass = "app.hexavore.gradle.AndroidLibraryConventionPlugin"
        }
        register("androidLibraryCompose") {
            id = "hexavore.android.library.compose"
            implementationClass = "app.hexavore.gradle.AndroidLibraryComposeConventionPlugin"
        }
        register("androidApplication") {
            id = "hexavore.android.application"
            implementationClass = "app.hexavore.gradle.AndroidApplicationConventionPlugin"
        }
        register("androidHilt") {
            id = "hexavore.android.hilt"
            implementationClass = "app.hexavore.gradle.HiltConventionPlugin"
        }
        register("androidFeature") {
            id = "hexavore.android.feature"
            implementationClass = "app.hexavore.gradle.AndroidFeatureConventionPlugin"
        }
    }
}
