package app.hexavore.core.testing

import app.hexavore.domain.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Une horloge qu'on positionne. [instant] est modifiable, pour passer minuit sans refaire
 * le décor.
 */
class FixedClock(var instant: Instant, private val zone: ZoneId = ZoneId.of("Europe/Paris")) : Clock {
    override fun now(): Instant = instant

    override fun today(): LocalDate = instant.atZone(zone).toLocalDate()

    override fun zone(): ZoneId = zone

    companion object {
        /** Une horloge à midi d'une date locale, loin des frontières de journée. */
        fun atNoon(date: LocalDate, zone: ZoneId = ZoneId.of("Europe/Paris")): FixedClock =
            FixedClock(date.atTime(NOON_HOUR, 0).atZone(zone).toInstant(), zone)

        private const val NOON_HOUR = 12
    }
}
