plugins {
    id("hexavore.android.library.compose")
}

android {
    namespace = "app.hexavore.core.designsystem"
}

dependencies {
    // Une dependance de ressources : le theme de fenetre doit descendre de
    // `Theme.AppCompat`.
    implementation(libs.androidx.appcompat)

    // `WindowCompat` : le contenu sous les barres, et leurs icones.
    implementation(libs.androidx.core.ktx)

    // api : les macros sont dans la signature des composants.
    api(projects.domain)

    api(platform(libs.androidx.compose.bom))
    api(libs.androidx.compose.material3)
    api(libs.androidx.compose.ui)
    api(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.ui.tooling.preview)

    debugImplementation(libs.androidx.compose.ui.tooling)

    // Le filtre des champs numeriques se teste sans Compose.
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

// Les ressources lues par `LauncherIconTest`, entree de la tache.
tasks.withType<Test>().configureEach {
    inputs.dir("src/main/res").withPropertyName("resources").withPathSensitivity(PathSensitivity.RELATIVE)
}
