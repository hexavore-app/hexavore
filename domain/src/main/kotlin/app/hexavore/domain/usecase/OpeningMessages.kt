package app.hexavore.domain.usecase

import app.hexavore.domain.appearance.AppearanceSettings
import app.hexavore.domain.opening.Novelty
import app.hexavore.domain.opening.OpeningAnswer
import app.hexavore.domain.opening.OpeningContext
import app.hexavore.domain.opening.OpeningLedger
import app.hexavore.domain.opening.OpeningMessage
import app.hexavore.domain.opening.OpeningRecord
import app.hexavore.domain.opening.OpeningRules
import app.hexavore.domain.opening.OpeningSituation
import app.hexavore.domain.opening.OpeningTip
import app.hexavore.domain.opening.TipSettings
import app.hexavore.domain.progress.GrowthKind
import app.hexavore.domain.time.Clock
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.Instant

/**
 * Ce que l'accueil dit en s'ouvrant, et surtout quand il se tait.
 *
 * Une ouverture est un retour sur l'accueil après [OpeningRules.ABSENCE], ou la première.
 * Aucun message avant la [OpeningRules.FIRST_MESSAGE]e, un au plus par ouverture, et
 * [OpeningRules.SPACING] ouvertures entre deux. Les nouveautés d'une mise à jour passent avant
 * tout, au premier passage tranquille de l'accueil qui la suit, et occupent cette ouverture.
 * Un joker posé s'annonce à l'ouverture qui suit, hors de ce rythme. Le choix de ce qui
 * pousse passe ensuite en premier, une fois, puis
 * la demande d'avis tant qu'on n'y a pas répondu. Rien pendant le tour guidé ni à côté d'un rapport de plantage.
 * Aucune notification ni travail de fond.
 */
class OpeningMessages(
    private val ledger: OpeningLedger,
    private val tips: TipSettings,
    private val context: OpeningContext,
    private val clock: Clock,
    private val appearance: AppearanceSettings,
    private val installed: Int,
) {
    /**
     * L'accueil vient de paraître.
     *
     * @return le message de cette ouverture, ou `null` (presque toujours). Un message rendu
     *   est déjà noté comme montré.
     */
    suspend fun onHomeStarted(): OpeningMessage? {
        val now = clock.now()
        val before = ledger.read()
        val opening = before.opensAt(now)
        val record = if (opening) before.counted(now) else before.copy(lastSeenAt = now)

        val missed = Novelty.between(before.lastVersion(), installed)
        if (missed.isNotEmpty()) {
            // Pendant le tour ou à côté d'un rapport de plantage, elles attendent le passage suivant.
            val situation = context.current().takeIf { it.quiet }
            val news = situation?.let { OpeningMessage.News(missed, it.stage) }
            ledger.write(news?.let(record.copy(versionSeen = installed)::showing) ?: record)
            return news
        }

        val current = record.copy(versionSeen = installed)
        val message = if (opening) choose(current) else null
        ledger.write(message?.let(current::showing) ?: current)
        return message
    }

    /**
     * La dernière version dont les nouveautés ont été dites. Sans trace : une installation
     * neuve si l'accueil n'a jamais paru (rien à lui annoncer), sinon une mise à jour depuis
     * une version qui ne notait pas la sienne.
     */
    private fun OpeningRecord.lastVersion(): Int =
        versionSeen ?: if (openings == 0) installed else OpeningRules.UNRECORDED_VERSION

    /** L'accueil vient de s'effacer : c'est de cet instant que la prochaine absence se mesure. */
    suspend fun onHomeStopped() {
        ledger.write(ledger.read().copy(lastSeenAt = clock.now()))
    }

    /** Ce qu'on a répondu au message de cette ouverture. */
    suspend fun answer(answer: OpeningAnswer) {
        when (answer) {
            OpeningAnswer.SEEN -> Unit
            OpeningAnswer.NO_MORE_TIPS -> tips.setEnabled(false)
            OpeningAnswer.RATED, OpeningAnswer.ALREADY_RATED, OpeningAnswer.NEVER ->
                ledger.write(ledger.read().copy(ratingClosed = true))

            OpeningAnswer.LATER -> {
                val record = ledger.read()
                ledger.write(record.copy(ratingAfter = record.openings + OpeningRules.RATING_SNOOZE))
            }

            OpeningAnswer.GROWTH_PLANT -> appearance.setGrowthKind(GrowthKind.PLANT)
            OpeningAnswer.GROWTH_CRYSTAL -> appearance.setGrowthKind(GrowthKind.CRYSTAL)
        }
    }

    /** Le message dû, s'il y en a un. */
    private suspend fun choose(record: OpeningRecord): OpeningMessage? {
        val situation = context.current().takeIf { it.quiet } ?: return null
        return record.jokerNews(situation)
            ?: if (record.dueForMessage()) {
                record.growthChoice(
                    situation,
                ) ?: record.rating() ?: tip(record, situation)
            } else {
                null
            }
    }

    private suspend fun tip(record: OpeningRecord, situation: OpeningSituation): OpeningMessage? {
        if (!tips.observe().first()) return null
        return OpeningTip.entries
            .firstOrNull { it !in record.tipsShown && it.audience.includes(situation.aiConfigured) }
            ?.let(OpeningMessage::Tip)
    }
}

/** Est-ce une ouverture ? La première, ou un retour après une absence assez longue. */
private fun OpeningRecord.opensAt(now: Instant): Boolean =
    lastSeenAt == null || Duration.between(lastSeenAt, now) >= OpeningRules.ABSENCE

/** Le registre d'une ouverture de plus. */
private fun OpeningRecord.counted(now: Instant): OpeningRecord = copy(openings = openings + 1, lastSeenAt = now)

/** La demande d'avis, tant qu'elle n'est ni close ni repoussée au-delà de cette ouverture. */
private fun OpeningRecord.rating(): OpeningMessage? =
    OpeningMessage.Rating.takeIf { !ratingClosed && openings >= ratingAfter }

/** Le choix de ce qui pousse, tant qu'il n'a pas été proposé. */
private fun OpeningRecord.growthChoice(situation: OpeningSituation): OpeningMessage? =
    OpeningMessage.GrowthChoice(situation.stage).takeIf { !growthOffered }

/** Les jours gelés que l'on n'a pas encore annoncés. */
private fun OpeningRecord.jokerNews(situation: OpeningSituation): OpeningMessage? = situation.frozen
    .filter { day -> jokerAnnounced == null || day > jokerAnnounced }
    .toSet()
    .takeIf { it.isNotEmpty() }
    ?.let(OpeningMessage::JokerUsed)

/** Assez d'ouvertures depuis l'installation, et depuis le dernier message. */
private fun OpeningRecord.dueForMessage(): Boolean = openings >= OpeningRules.FIRST_MESSAGE &&
    (lastMessageAt == null || openings - lastMessageAt >= OpeningRules.SPACING)

/** Le registre d'une ouverture qui montre ce message. */
private fun OpeningRecord.showing(message: OpeningMessage): OpeningRecord = copy(
    lastMessageAt = openings,
    tipsShown = if (message is OpeningMessage.Tip) tipsShown + message.tip else tipsShown,
    jokerAnnounced = if (message is OpeningMessage.JokerUsed) message.frozen.max() else jokerAnnounced,
    growthOffered = growthOffered ||
        message is OpeningMessage.GrowthChoice ||
        (message is OpeningMessage.News && Novelty.GROWTH in message.novelties),
)
