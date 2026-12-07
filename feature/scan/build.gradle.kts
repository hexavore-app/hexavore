plugins {
    id("hexavore.android.feature")
}

android {
    namespace = "app.hexavore.feature.scan"
}

dependencies {
    // La seule dependance d'un :feature vers un :integration : une camera est une surface,
    // pas un port.
    implementation(projects.integration.scanner)

    // La demande de permission a l'execution, et sa lecture.
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
}
