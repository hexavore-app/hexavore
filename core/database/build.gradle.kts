plugins {
    id("hexavore.android.library")
    id("hexavore.android.hilt")
}

android {
    namespace = "app.hexavore.core.database"

    // Robolectric et les ressources Android, pour SQLite sur la JVM.
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    // Les schemas exportes, ressources du test de migration.
    sourceSets.getByName("test") {
        assets.srcDir("$projectDir/schemas")
    }
}

ksp {
    // Les schemas, versionnes : le test de migration les compare.
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    // api : le DAO et ses types sont exposes.
    api(libs.androidx.room.runtime)
    api(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.robolectric)
    testImplementation(libs.junit4)
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.vintage.engine)
    testRuntimeOnly(libs.junit.platform.launcher)
}
