package app.hexavore.domain.usecase

import app.hexavore.domain.ai.AiCredentials
import app.hexavore.domain.ai.activeConfiguration
import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.notice.KeyRejection
import app.hexavore.domain.notice.Notice
import app.hexavore.domain.notice.NoticeSettings
import app.hexavore.domain.notice.WEIGHT_SILENCE_DAYS
import app.hexavore.domain.profile.WeightEntry
import app.hexavore.domain.profile.WeightLog
import app.hexavore.domain.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Ce qui mérite une pastille, en un seul flux que tous les écrans lisent. Une pastille
 * éteinte par son réglage n'est même pas évaluée.
 *
 * Chaque règle décrit une situation et s'éteint quand elle cesse :
 *
 * - aucun fournisseur → une clé enregistrée l'éteint ;
 * - clé refusée au dernier appel → une analyse réussie l'éteint ;
 * - pas de pesée depuis [WEIGHT_SILENCE_DAYS] jours → une pesée l'éteint ;
 * - hier vide **alors que l'avant-veille ne l'était pas** → une ligne sur hier l'éteint.
 *   L'avant-veille distingue l'oubli de l'abandon.
 */
class ObserveNotices(
    private val settings: NoticeSettings,
    private val credentials: AiCredentials,
    private val rejection: KeyRejection,
    private val weights: WeightLog,
    private val diary: DiaryRepository,
    private val clock: Clock,
) {
    operator fun invoke(): Flow<Set<Notice>> = combine(
        settings.observe(),
        credentials.observe(),
        rejection.observe(),
        weights.observeLatest(),
        // Les deux journees en un flux, pour que la pastille ne clignote pas entre deux
        // emissions.
        diary.observeRange(clock.today().minusDays(2), clock.today().minusDays(1)),
    ) { allumees, setup, refusee, pesee, veilles ->
        val hier = veilles.filter { it.date == clock.today().minusDays(1) }
        val avantHier = veilles.filter { it.date == clock.today().minusDays(2) }

        buildSet {
            if (setup.activeConfiguration() == null) add(Notice.AI_NOT_CONFIGURED)
            // Une cle refusee n'a de sens que s'il y en a une active ; sinon
            // AI_NOT_CONFIGURED le dit deja.
            if (refusee && setup.activeConfiguration() != null) add(Notice.AI_KEY_REJECTED)
            if (pesee.isStale(clock.today())) add(Notice.WEIGHT_STALE)
            if (hier.isEmpty() && avantHier.isNotEmpty()) add(Notice.YESTERDAY_EMPTY)
        }.intersect(allumees)
    }
}

/** La pesée est-elle trop vieille, ou absente (absente compte) ? Comparée en jours. */
private fun WeightEntry?.isStale(today: LocalDate): Boolean =
    this == null || ChronoUnit.DAYS.between(date, today) >= WEIGHT_SILENCE_DAYS
