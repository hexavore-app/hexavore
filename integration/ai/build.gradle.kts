plugins {
    id("hexavore.android.library")
    id("hexavore.android.hilt")
    // Les DTO @Serializable.
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "app.hexavore.integration.ai"
}

dependencies {
    // Ce module implemente un port declare par le domaine : la fleche remonte.
    api(projects.domain)

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    // La meme pile que pour Open Food Facts : un client, un intercepteur de redaction.
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)

    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(projects.core.testing)
    // Un vrai serveur local, pour eprouver ce qui vit sous Retrofit. JUnit 4 vient avec :
    // MockWebServer herite d'ExternalResource, sinon la classe manque a l'execution.
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.junit4)
    testRuntimeOnly(libs.junit.platform.launcher)
}

// Les prompts lus par `PromptAssetsTest`, entree de la tache.
tasks.withType<Test>().configureEach {
    inputs.dir("src/main/assets").withPropertyName("assets").withPathSensitivity(PathSensitivity.RELATIVE)
}
