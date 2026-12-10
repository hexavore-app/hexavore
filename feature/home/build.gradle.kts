plugins {
    id("hexavore.android.feature")
}

android {
    namespace = "app.hexavore.feature.home"
}

dependencies {
    // Le calendrier de l'accueil, paresseux (LazyRow, LazyColumn). Licence MIT.
    implementation(libs.calendar.compose)

    // `BackHandler` ramene a aujourd'hui ; `rememberLauncherForActivityResult` demande les
    // notifications.
    implementation(libs.androidx.activity.compose)
}
