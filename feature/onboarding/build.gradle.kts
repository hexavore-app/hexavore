plugins {
    id("hexavore.android.feature")
}

android {
    namespace = "app.hexavore.feature.onboarding"
}

dependencies {
    // `BackHandler` recule d'une etape ; `rememberLauncherForActivityResult` demande les
    // notifications.
    implementation(libs.androidx.activity.compose)
}
