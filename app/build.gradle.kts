import java.util.Properties

plugins {
    id("hexavore.android.application")
    id("hexavore.android.hilt")
}

/**
 * La cle de televersement, hors du depot (.gitignore). Sans elle, le build reussit et le
 * bundle sort non signe : la CI ne signe jamais.
 */
val signingProperties: Properties? =
    rootProject
        .file("keystore.properties")
        .takeIf { it.exists() }
        ?.let { file -> Properties().apply { file.inputStream().use { stream -> load(stream) } } }

/**
 * La cle Gemini des tests d'IA reelle, lue dans `.env` (ignore par git, modele dans
 * `.env.example`). Elle ne part dans aucun APK : elle passe en argument d'instrumentation.
 */
val cleGemini: String? =
    providers
        .fileContents(rootProject.layout.projectDirectory.file(".env"))
        .asText
        .orNull
        ?.lineSequence()
        ?.map { it.trim() }
        ?.firstOrNull { it.startsWith("GEMINI_API_KEY=") }
        ?.substringAfter('=')
        ?.trim()
        ?.removeSurrounding("\"")
        ?.takeIf { it.isNotEmpty() }

/**
 * Les tests d'IA reelle, seulement avec `-Pia` : ils appellent Gemini et consomment le
 * quota de la cle, la matrice les jouerait sept fois.
 */
val iaReelle: Boolean = providers.gradleProperty("ia").isPresent

/**
 * Les paliers d'Android verifies : 26 (minSdk), 30 (stockage cloisonne), 31 (alarmes,
 * materiel graphique), 33 (notifications, langue par application), 34 (services en
 * avant-plan), 35 (bord-a-bord impose), 36 (cible).
 */
private val matriceAndroid = mapOf(
    "api26" to 26,
    "api30" to 30,
    "api31" to 31,
    "api33" to 33,
    "api34" to 34,
    "api35" to 35,
    "api36" to 36,
)

/**
 * En deca, pas d'image de test allegee. `val` : pas de `const val` hors objet dans un
 * script.
 */
private val premierAtd = 30

android {
    namespace = "app.hexavore"

    defaultConfig {
        // Verrouille depuis la premiere publication : le changer cree une autre
        // application.
        applicationId = "app.hexavore"
        targetSdk =
            libs.versions.targetSdk
                .get()
                .toInt()
        versionCode =
            libs.versions.versionCode
                .get()
                .toInt()
        versionName = libs.versions.versionName.get()

        // `AndroidJUnitRunner`, pas un lanceur Hilt : les tests sur appareil tournent sur
        // le vrai graphe.
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Chaque methode part d'une installation neuve : le tour ne se montre qu'une fois,
        // et les plats d'une methode restaient dans la suivante.
        testInstrumentationRunnerArguments["clearPackageData"] = "true"

        // Sans `-Pia`, les tests d'IA reelle sont ecartes ; avec, ils sont seuls a
        // tourner, et la cle de `.env` les accompagne.
        if (iaReelle) {
            testInstrumentationRunnerArguments["annotation"] = "app.hexavore.IaReelle"
            cleGemini?.let { testInstrumentationRunnerArguments["geminiApiKey"] = it }
        } else {
            testInstrumentationRunnerArguments["notAnnotation"] = "app.hexavore.IaReelle"
        }
    }

    // La langue par application, generee par AGP depuis les `values-<langue>/`.
    // `resources.properties` declare la langue de `values/`.
    androidResources {
        generateLocaleConfig = true
    }

    // BuildConfig pour VERSION_NAME, exige par le User-Agent d'Open Food Facts.
    buildFeatures {
        buildConfig = true
    }

    signingConfigs {
        // `create` : `release` n'existe pas d'office.
        signingProperties?.let { properties ->
            create("release") {
                // Des barres obliques meme sous Windows : `.properties` lit la
                // contre-oblique comme un echappement.
                storeFile = rootProject.file(properties.getProperty("storeFile"))
                storePassword = properties.getProperty("storePassword")
                keyAlias = properties.getProperty("keyAlias")
                keyPassword = properties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // La version de developpement cohabite avec la release.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            // Nulle sur une machine sans cle : le bundle sort alors non signe.
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    testOptions {
        // Un processus par methode, avec `clearPackageData`.
        execution = "ANDROIDX_TEST_ORCHESTRATOR"

        // Animations coupees : UiAutomator attend une fenetre au repos, que le tour ne
        // laisse jamais.
        animationsDisabled = true

        /**
         * Les versions d'Android du tour d'ecrans, declarees ici pour que la matrice soit
         * la meme partout. API 26 en fait partie. `aosp-atd` quand il existe. Aucune image
         * n'a One UI : voir docs/developpement.md (Remote Test Lab).
         */
        managedDevices {
            localDevices {
                matriceAndroid.forEach { (nom, palier) ->
                    create(nom) {
                        device = "Pixel 6"
                        apiLevel = palier
                        systemImageSource = if (palier >= premierAtd) "aosp-atd" else "aosp"
                    }
                }
            }
            groups {
                create("matrice") {
                    matriceAndroid.keys.forEach { targetDevices.add(localDevices[it]) }
                }
                // Les deux bornes, pour une pull request.
                create("bornes") {
                    targetDevices.add(localDevices["api26"])
                    targetDevices.add(localDevices["api36"])
                }
            }
        }
    }
}

dependencies {
    implementation(projects.domain)
    implementation(projects.core.common)
    implementation(projects.core.designsystem)
    // Le balayage des photos de capture au demarrage.
    implementation(projects.core.media)
    implementation(projects.core.ui)
    implementation(projects.feature.home)
    implementation(projects.feature.entry)
    implementation(projects.feature.scan)
    implementation(projects.feature.capture)
    implementation(projects.feature.search)
    implementation(projects.feature.onboarding)
    implementation(projects.feature.settings)
    implementation(projects.feature.weight)
    implementation(projects.feature.progress)
    implementation(projects.data.diary)
    implementation(projects.data.food)
    implementation(projects.data.profile)
    implementation(projects.data.progress)
    implementation(projects.integration.openfoodfacts)
    implementation(projects.integration.ai)
    implementation(projects.integration.reminders)
    implementation(projects.integration.reports)
    implementation(projects.data.settings)
    implementation(projects.data.backup)

    // La fabrique de travailleurs de Hilt.
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    // AppCompat pour `setApplicationLocales` seulement.
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)

    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.navigation.compose)

    debugImplementation(libs.androidx.compose.ui.tooling)

    // Le tour de l'application, joue sur un appareil ou un emulateur.
    testImplementation(projects.core.testing)
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kotlinx.coroutines.test)
    testRuntimeOnly(libs.junit.platform.launcher)

    androidTestImplementation(libs.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.core)
    // UiAutomator : la feuille du + est une autre fenetre.
    androidTestImplementation(libs.androidx.test.uiautomator)
    // L'orchestrateur s'installe a cote de l'APK de test.
    androidTestUtil(libs.androidx.test.orchestrator)
}
