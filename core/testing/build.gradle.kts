plugins {
    // Kotlin/JVM : les faux n'ont pas besoin d'Android.
    id("hexavore.jvm.library")
}

dependencies {
    // api : ce module expose des types du domaine dans ses signatures.
    api(projects.domain)
    implementation(libs.kotlinx.coroutines.core)

    // `firstAfter` est un outil de verification : il a ses tests.
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
