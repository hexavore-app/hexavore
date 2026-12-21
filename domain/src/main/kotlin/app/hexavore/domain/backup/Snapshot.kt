package app.hexavore.domain.backup

import app.hexavore.domain.diary.Dish
import app.hexavore.domain.diary.FavoriteDish
import app.hexavore.domain.food.Food
import app.hexavore.domain.goal.AdjustmentSetup
import app.hexavore.domain.goal.Goal
import app.hexavore.domain.profile.UserProfile
import app.hexavore.domain.profile.WeightEntry
import app.hexavore.domain.progress.StoredProgress
import java.time.Instant

/**
 * La version du **format de fichier**, pas de l'application. Incrémentée à chaque
 * changement incompatible (renommer, retirer, changer le sens d'un champ), avec une
 * migration ; un champ facultatif ajouté ne l'incrémente pas.
 */
const val SNAPSHOT_FORMAT_VERSION = 1

/**
 * Tout ce que l'utilisateur a écrit, à un instant donné.
 *
 * Ni clé d'API (un test le vérifie sur les octets), ni mot de passe Open Food Facts, ni
 * base CIQUAL, ni identifiant d'appareil. Les photos voyagent à côté, dans l'archive.
 * [foods] porte tout le catalogue local, fiches de l'ANSES comprises : elles y ont un
 * identifiant propre à l'installation que le journal cite.
 */
data class Snapshot(
    val exportedAt: Instant,
    val appVersion: String,
    val profile: UserProfile? = null,
    val goals: List<Goal> = emptyList(),
    val weights: List<WeightEntry> = emptyList(),
    val dishes: List<Dish> = emptyList(),
    val foods: List<Food> = emptyList(),
    val favorites: List<FavoriteDish> = emptyList(),
    /**
     * L'état de l'adaptation hebdomadaire : une décision de l'utilisateur, restaurée avec
     * le reste.
     */
    val adjustment: AdjustmentSetup = AdjustmentSetup(),
    /**
     * Ce que la progression a figé : paliers, meilleures séries et plancher de points. À la
     * restauration, le plancher de points repart du journal lu ([RestoreArchive]) ; le reste
     * est repris tel quel. Vide dans un fichier plus ancien.
     */
    val progress: StoredProgress = StoredProgress(),
) {
    /** De quoi reconnaître un fichier sans l'ouvrir entièrement. */
    val entryCount: Int get() = dishes.sumOf { it.entries.size }
}
