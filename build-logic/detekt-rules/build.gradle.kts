plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.ktlint)
}

// La coordonnee que le build principal declare dans detektPlugins.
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
    // compileOnly : detekt fournit son API a l'execution.
    compileOnly(libs.detekt.api)

    testImplementation(libs.detekt.api)
    testImplementation(libs.detekt.test)

    // compileContentForTest : un fichier au nom choisi, pour TimeOutsideClock.
    testImplementation(libs.detekt.test.utils)
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
}

// Apres avoir modifie une regle, le demon Gradle peut executer l'ancienne (chargeur mis en
// cache) : `gradlew --stop`. La CI n'est pas concernee.
