package app.hexavore.integration.reminders

import java.time.Duration
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Le délai avant la prochaine sonnerie : demain si l'heure est passée ou tout juste
 * atteinte, aujourd'hui sinon. Calculé par le fuseau : un jour peut faire 23 ou 25 heures.
 */
internal fun delayUntil(target: LocalTime, from: ZonedDateTime, zone: ZoneId): Duration {
    val today = from.withZoneSameInstant(zone).toLocalDate().atTime(target).atZone(zone)
    val next = if (today.isAfter(from)) today else today.plusDays(1)
    return Duration.between(from, next)
}
