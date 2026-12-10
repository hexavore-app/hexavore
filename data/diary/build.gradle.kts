plugins {
    id("hexavore.android.library")
    id("hexavore.android.hilt")
}

android {
    namespace = "app.hexavore.data.diary"

    // Robolectric, pour SQLite sur la JVM.
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    // :data depend de :domain, jamais l'inverse.
    api(projects.domain)
    implementation(projects.core.database)

    implementation(libs.kotlinx.coroutines.core)
    // Pour SharedPreferences.edit {} : un commit qu'on ne peut pas oublier.
    implementation(libs.androidx.core.ktx)

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)

    // JUnit 4 et le moteur vintage : Robolectric est un lanceur JUnit 4.
    testImplementation(projects.core.testing)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.robolectric)
    testImplementation(libs.junit4)
    testRuntimeOnly(libs.junit.vintage.engine)
}
