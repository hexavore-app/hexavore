plugins {
    id("hexavore.android.library")
    id("hexavore.android.hilt")
}

android {
    namespace = "app.hexavore.core.common"
}

dependencies {
    // api : les liaisons Hilt exposent les ports du domaine.
    api(projects.domain)

    implementation(libs.kotlinx.coroutines.core)

    // Un jeu de cas pour les deux implementations du jour.
    testImplementation(projects.core.testing)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
