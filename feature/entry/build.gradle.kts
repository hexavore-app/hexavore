plugins {
    id("hexavore.android.feature")
}

android {
    namespace = "app.hexavore.feature.entry"
}

dependencies {
    // L'appareil photo et la galerie : dans :core:media, un :feature n'en importe pas un
    // autre.
    implementation(projects.core.media)

    // `BackHandler` : confirmer avant de jeter un brouillon.
    implementation(libs.androidx.activity.compose)
}
