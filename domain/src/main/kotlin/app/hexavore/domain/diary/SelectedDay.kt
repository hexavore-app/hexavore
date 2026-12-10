package app.hexavore.domain.diary

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * Le jour que l'utilisateur regarde.
 *
 * `null` veut dire aujourd'hui, pas la date du jour : laissée ouverte la nuit,
 * l'application passe au lendemain. C'est un port et non un argument de navigation, parce
 * que l'écran de validation est atteint par quatre chemins. Rien ne le persiste : rouvrir
 * l'application montre aujourd'hui.
 */
interface SelectedDay {
    fun observe(): Flow<LocalDate?>

    /** Le jour regardé, sans suspendre : un brouillon se fabrique dans la foulée d'un geste. */
    fun current(): LocalDate?

    /** `null` pour revenir à aujourd'hui. */
    fun select(date: LocalDate?)
}
