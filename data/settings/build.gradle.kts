plugins {
    id("hexavore.android.library")
    id("hexavore.android.hilt")
}

android {
    namespace = "app.hexavore.data.settings"

    // De vraies preferences et un vrai Keystore sous Robolectric.
    testOptions { unitTests.isIncludeAndroidResources = true }
}

dependencies {
    // Pour `setApplicationLocales` seulement : la seule API qui impose une langue de 26 a
    // 36.
    implementation(libs.androidx.appcompat)

    // Ce module implemente deux ports declares par le domaine : la fleche remonte.
    api(projects.domain)

    implementation(libs.kotlinx.coroutines.core)
    // SharedPreferences.edit {}.
    implementation(libs.androidx.core.ktx)

    testImplementation(projects.core.testing)
    testImplementation(libs.androidx.test.core)
    // Robolectric est un lanceur JUnit 4 : junit4 et le moteur vintage.
    testImplementation(libs.robolectric)
    testImplementation(libs.junit4)
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kotlinx.coroutines.test)
    testRuntimeOnly(libs.junit.vintage.engine)
    testRuntimeOnly(libs.junit.platform.launcher)
}
