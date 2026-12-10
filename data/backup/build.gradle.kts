plugins {
    id("hexavore.android.library")
    id("hexavore.android.hilt")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "app.hexavore.data.backup"

    // Robolectric, pour la vraie base SQLite sur la JVM.
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    // La version ecrite dans chaque sauvegarde, lue dans le catalogue.
    buildFeatures {
        buildConfig = true
    }

    defaultConfig {
        buildConfigField("String", "VERSION_LABEL", "\"${libs.versions.versionName.get()}\"")
    }
}

dependencies {
    api(projects.domain)
    implementation(projects.core.database)

    // Les mappeurs de ces modules, pas une seconde copie.
    implementation(projects.data.diary)
    implementation(projects.data.food)
    implementation(projects.data.profile)

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)

    testImplementation(projects.core.testing)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.robolectric)
    testImplementation(libs.junit4)
    testRuntimeOnly(libs.junit.vintage.engine)
}
