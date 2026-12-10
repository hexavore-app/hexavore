package app.hexavore.domain.profile

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** Le profil, unique. `null` avant l'onboarding, ce qui décide de l'écran d'ouverture. */
interface Profiles {
    fun observeProfile(): Flow<UserProfile?>

    suspend fun save(profile: UserProfile)
}

/** Une pesée. Une par jour : la dernière du jour remplace la précédente. */
data class WeightEntry(val date: LocalDate, val weightKg: Double)

/**
 * Le journal de poids. Une pesée par jour, la dernière gagne : trois pesées un matin
 * fausseraient la moyenne mobile. On stocke le poids brut ; le lissage est un calcul.
 */
interface WeightLog {
    /**
     * Toutes les pesées, la plus ancienne d'abord (l'ordre de la courbe). Pas de plage :
     * une pesée par jour, dix ans tiennent en trois mille couples.
     */
    fun observeHistory(): Flow<List<WeightEntry>>

    /** La dernière pesée connue, celle qui sert au calcul de l'objectif. */
    fun observeLatest(): Flow<WeightEntry?>

    suspend fun record(entry: WeightEntry)

    /**
     * Retire la pesée de [date], s'il y en a une. Par la date, car il n'y en a qu'une par
     * jour.
     */
    suspend fun delete(date: LocalDate)
}
