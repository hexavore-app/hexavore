package app.hexavore.domain.time

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Le temps présent. Tout le code lit l'heure ici, jamais par `LocalDate.now()` ni
 * `System.currentTimeMillis()` (la règle detekt `TimeOutsideClock` le tient) : la moitié de
 * l'application dépend du jour, et ses règles doivent se tester sans attendre minuit.
 */
interface Clock {
    /** Instant courant, en UTC. Base de tout horodatage stocké. */
    fun now(): Instant

    /**
     * Le jour courant dans le fuseau de l'utilisateur. Distinct de [now] : le journal
     * raisonne en journées locales.
     */
    fun today(): LocalDate

    /**
     * Le fuseau qui convertit un instant en journée, exposé pour qu'un test joue un
     * changement d'heure.
     */
    fun zone(): ZoneId
}
