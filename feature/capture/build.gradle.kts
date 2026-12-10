plugins {
    id("hexavore.android.feature")
}

android {
    namespace = "app.hexavore.feature.capture"
}

dependencies {
    // L'appareil photo, la galerie et la reduction JPEG, partages avec la validation.
    implementation(projects.core.media)
}
