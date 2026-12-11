plugins {
    id("hexavore.android.library.compose")
}

android {
    namespace = "app.hexavore.core.uitesting"
}

dependencies {
    // api : les tests d'ecrans ecrivent contre la regle et ses finders.
    api(platform(libs.androidx.compose.bom))
    api(libs.androidx.compose.ui.test.junit4)
    api(libs.androidx.compose.material3)
    api(libs.junit4)
    implementation(projects.core.designsystem)
}
