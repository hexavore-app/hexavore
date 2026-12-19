plugins {
    id("hexavore.android.library")
    // Pour l'etat @Serializable des tests.
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "app.hexavore.core.ui"
}

dependencies {
    // api : SavedStateHandle et le serialiseur paraissent dans la signature de FormMemory.
    api(libs.androidx.lifecycle.viewmodel.savedstate)
    api(libs.kotlinx.serialization.core)
    // api : NavController paraît dans la signature de popKeepingRoot.
    api(libs.androidx.navigation.compose)

    // Le format, lui, reste ici : aucun ecran n'a a savoir que c'est du JSON.
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
