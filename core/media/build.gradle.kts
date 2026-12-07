plugins {
    id("hexavore.android.library.compose")
}

android {
    namespace = "app.hexavore.core.media"
}

dependencies {
    // Le declencheur photo et le selecteur de galerie.
    implementation(libs.androidx.activity.compose)

    // FileProvider : un chemin brut leve FileUriExposedException.
    implementation(libs.androidx.core.ktx)

    implementation(libs.kotlinx.coroutines.core)

    // La reduction se teste sans appareil.
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
