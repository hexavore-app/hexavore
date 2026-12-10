plugins {
    id("hexavore.android.library")
    id("hexavore.android.hilt")
    // Les DTO @Serializable.
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "app.hexavore.integration.openfoodfacts"
}

dependencies {
    // Ce module implemente un port declare par le domaine : la fleche remonte.
    api(projects.domain)

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)

    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(projects.core.testing)
    // Un vrai serveur local, pour l'en-tete et le retrait exponentiel. JUnit 4 vient avec
    // MockWebServer (ExternalResource) ; les cas restent en JUnit 5.
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.junit4)
    testRuntimeOnly(libs.junit.platform.launcher)
}
