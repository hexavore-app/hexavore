package app.hexavore.feature.settings

import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import app.hexavore.core.ui.popKeepingRoot
import app.hexavore.domain.ai.AiProvider
import app.hexavore.domain.diary.FavoriteDishId
import kotlinx.serialization.Serializable

/**
 * Le hub : l'accueil y mène, et les sections mènent aux écrans.
 */
@Serializable
data object SettingsDestination

/** Les réglages du profil. Aucun argument. */
@Serializable
data object ProfileDestination

/** Les fournisseurs d'IA, leurs clés et leurs modèles. Aucun argument. */
@Serializable
data object AiSettingsDestination

/** Le compte Open Food Facts, et l'instance visée. Aucun argument. */
@Serializable
data object ContributionSettingsDestination

/**
 * Exporter, restaurer, tout effacer. [atStart] : ouvert depuis l'onboarding, une
 * restauration réussie mène droit à l'accueil.
 */
@Serializable
data class BackupDestination(val atStart: Boolean = false)

/** Les quatre pastilles et leurs interrupteurs. Aucun argument. */
@Serializable
data object NoticeSettingsDestination

/** Le thème, et bientôt le système d'unités. Aucun argument. */
@Serializable
data object AppearanceDestination

/** Garder les photos des plats, et les effacer. Aucun argument. */
@Serializable
data object PhotoSettingsDestination

/**
 * Comment obtenir une clé chez ce fournisseur. Le fournisseur voyage en chaîne :
 * `AiProvider` n'a pas à se sérialiser.
 */
@Serializable
data class AiKeyRetrievalDestination(val provider: String)

/** Les plats enregistrés, et le chemin pour les corriger. Aucun argument. */
@Serializable
data object FavoritesSettingsDestination

/** Le dépôt, le site et l'adresse. Aucun argument. */
@Serializable
data object ContactDestination

/**
 * À propos : version, confidentialité, avertissement médical, provenance des données,
 * licences.
 */
@Serializable
data object AboutDestination

fun NavController.navigateToSettings() = navigate(SettingsDestination)

/** La restauration d'un nouveau téléphone, depuis la première étape de l'onboarding. */
fun NavController.navigateToRestoreAtStart() = navigate(BackupDestination(atStart = true))

/**
 * « Obtenir ma clé » : le guide du fournisseur recommandé, posé sur les réglages d'IA, où
 * l'on revient pour coller la clé. Sans recommandé, les réglages seuls.
 */
fun NavController.navigateToKeyGuide() {
    navigate(AiSettingsDestination)
    AiProvider.entries.firstOrNull { it.recommended }?.let { navigate(AiKeyRetrievalDestination(it.name)) }
}

/**
 * Les écrans de réglages. Le retour rend l'écran précédent, quel qu'il soit : pas de
 * dépendance à `:feature:home`.
 */
fun NavGraphBuilder.settingsScreens(
    navController: NavController,
    /**
     * Ouvre un favori sur l'écran de saisie, fourni par `:app` (pas de dépendance à
     * `:feature:entry`).
     */
    onEditFavorite: (FavoriteDishId) -> Unit,
    /** Une restauration réussie depuis l'onboarding : l'accueil, fourni par `:app`. */
    onRestoredAtStart: () -> Unit,
) {
    composable<SettingsDestination> {
        SettingsHubRoute(
            sections = SettingsSections(
                onOpenProfile = { navController.navigate(ProfileDestination) },
                onOpenAi = { navController.navigate(AiSettingsDestination) },
                onOpenContribution = { navController.navigate(ContributionSettingsDestination) },
                onOpenBackup = { navController.navigate(BackupDestination()) },
                onOpenPhotos = { navController.navigate(PhotoSettingsDestination) },
                onOpenNotices = { navController.navigate(NoticeSettingsDestination) },
                onOpenAppearance = { navController.navigate(AppearanceDestination) },
                onOpenFavorites = { navController.navigate(FavoritesSettingsDestination) },
                onOpenContact = { navController.navigate(ContactDestination) },
                onOpenAbout = { navController.navigate(AboutDestination) },
            ),
            onClose = { navController.popKeepingRoot() },
        )
    }
    composable<ProfileDestination> {
        ProfileRoute(onClose = { navController.popKeepingRoot() })
    }
    aiScreens(navController)
    composable<ContributionSettingsDestination> {
        ContributionSettingsRoute(onClose = { navController.popKeepingRoot() })
    }
    composable<BackupDestination> { entry ->
        val atStart = entry.toRoute<BackupDestination>().atStart
        BackupRoute(
            onClose = { navController.popKeepingRoot() },
            onRestored = onRestoredAtStart.takeIf { atStart },
        )
    }
    composable<NoticeSettingsDestination> {
        NoticeSettingsRoute(onClose = { navController.popKeepingRoot() })
    }
    composable<AppearanceDestination> {
        AppearanceRoute(onClose = { navController.popKeepingRoot() })
    }
    composable<PhotoSettingsDestination> {
        PhotoSettingsRoute(onClose = { navController.popKeepingRoot() })
    }
    composable<FavoritesSettingsDestination> {
        FavoritesSettingsRoute(onClose = { navController.popKeepingRoot() }, onEdit = onEditFavorite)
    }
    composable<ContactDestination> {
        ContactRoute(onClose = { navController.popKeepingRoot() })
    }
    composable<AboutDestination> {
        AboutRoute(onClose = { navController.popKeepingRoot() })
    }
}

/**
 * Les deux écrans de l'IA : l'un ouvre l'autre sur un fournisseur, l'autre se referme une
 * fois le site ouvert.
 */
private fun NavGraphBuilder.aiScreens(navController: NavController) {
    composable<AiSettingsDestination> {
        AiSettingsRoute(
            onClose = { navController.popKeepingRoot() },
            onGetKey = { navController.navigate(AiKeyRetrievalDestination(it.name)) },
            // Un simple retour : la nouvelle est partie par `KeyAcceptance`.
            onValidated = { navController.popKeepingRoot() },
        )
    }
    composable<AiKeyRetrievalDestination> { entry ->
        // Relu par son nom, pas par `valueOf` : une route forgee ou ancienne ne fait pas
        // tomber l'application.
        val named = entry.toRoute<AiKeyRetrievalDestination>().provider
        val provider = AiProvider.entries.firstOrNull { it.name == named }

        if (provider == null) {
            LaunchedEffect(named) { navController.popKeepingRoot() }
        } else {
            AiKeyRetrievalRoute(provider = provider, onClose = { navController.popKeepingRoot() })
        }
    }
}
