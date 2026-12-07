package app.hexavore.core.common.time

import app.hexavore.domain.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/**
 * Le **seul** fichier autorisé à lire l'horloge de l'appareil (règle detekt
 * `TimeOutsideClock`, par nom de fichier : le déplacer impose de mettre à jour
 * `allowedFileNames` dans `config/detekt/detekt.yml`).
 */
class SystemClock @Inject constructor() : Clock {
    override fun now(): Instant = Instant.now()

    override fun today(): LocalDate = LocalDate.now(zone())

    /** Relu a chaque appel : on change de fuseau en voyage. */
    override fun zone(): ZoneId = ZoneId.systemDefault()
}
