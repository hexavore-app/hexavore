@file:Suppress("UnstableApiUsage")

pluginManagement {
    // Les regles detekt et les plugins de convention, un build inclus : ils tournent sur la
    // JVM de Gradle. Ici, il rend les plugins `hexavore.*` resolubles.
    includeBuild("build-logic")

    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    // Un depot propre a un module contournerait le catalogue.
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

// Une seconde fois, pour autre chose : substituer le projet local a
// `app.hexavore.buildlogic:detekt-rules`, que Gradle chercherait sinon sur Maven Central.
includeBuild("build-logic")

// projects.core.designsystem : une faute de frappe ne compile pas.
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

rootProject.name = "hexavore"

// Un module nait le jour ou il a un fichier a contenir.
include(":app")
include(":domain")
include(":core:designsystem")

// Les faux des ports, premieres implementations.
include(":core:testing")

// La regle Compose sous Robolectric et les controles d'accessibilite des tests d'ecrans.
include(":core:ui-testing")

// Les implementations de Clock et DispatcherProvider.
include(":core:common")
include(":core:database")
include(":data:diary")
include(":feature:home")

// L'ecran de validation, ou convergent les modes de saisie.
include(":feature:entry")

// :tooling:ciqual-import n'entre dans aucun APK. Ici et non dans build-logic : son parseur
// porte une regle du projet, testee par `./gradlew check`.
include(":tooling:ciqual-import")
include(":data:food")
include(":feature:search")

// :data:profile : profil, poids, objectifs. Un objectif n'est pas une entree de journal.
include(":data:profile")

// :data:settings : ranger une cle est du stockage local, pas de l'adaptation a un
// fournisseur.
include(":data:settings")
include(":feature:onboarding")

// :feature:settings porte le hub et ses ecrans.
include(":feature:settings")

// :integration adapte un service tiers, :data un stockage a nous.
include(":integration:openfoodfacts")

// :integration:scanner porte une composable : une camera est une surface, pas un port.
include(":integration:scanner")
include(":feature:scan")

// La reconnaissance par photo ou par description.
include(":integration:ai")

// Decrire ou photographier : le meme contrat, donc le meme ecran.
include(":feature:capture")

// :core:media : l'appareil photo, la galerie, les fichiers, la reduction JPEG, partages
// entre deux ecrans.
include(":core:media")

// :core:ui : la memoire d'une saisie a travers la mort du processus, partagee entre ecrans.
include(":core:ui")

// Le journal de poids, sa courbe et l'adaptation hebdomadaire, ouvert depuis l'accueil.
include(":feature:weight")

// La sauvegarde touche toutes les tables a la fois ; elle emprunte les mappeurs des
// autres :data.
include(":data:backup")

// La progression : ce que l'utilisateur a traverse, derive du journal et fige.
include(":data:progress")

// L'ecran de progression ; l'accueil n'en montre que trois lignes.
include(":feature:progress")

// Les rappels : un adaptateur vers le systeme.
include(":integration:reminders")

// Les rapports par courriel : plantage et proposition d'IA incorrecte.
include(":integration:reports")
