plugins {
    id("hexavore.android.feature")
}

android {
    namespace = "app.hexavore.feature.settings"

    // La version d'« A propos », lue dans le catalogue.
    buildFeatures {
        buildConfig = true
    }

    defaultConfig {
        buildConfigField("String", "VERSION_LABEL", "\"${libs.versions.versionName.get()}\"")
    }
}

dependencies {
    implementation(libs.androidx.activity.compose)
}
