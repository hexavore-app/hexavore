package app.hexavore.feature.entry

import app.hexavore.domain.ai.AiExchangeLog
import app.hexavore.domain.diary.EntryDraft
import app.hexavore.domain.diary.PhotoBytes
import app.hexavore.domain.diary.PhotoFile
import app.hexavore.domain.usecase.ReportAnalysis
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Ce qu'un signalement rassemble : le dernier échange, la photo déposée, les lignes
 * affichées. Les libellés viennent de l'écran (pas de `Context`). Le corps dit ce que
 * l'écran montrait, ce que les pièces jointes ne disent pas.
 */
class DraftReporting @Inject constructor(
    private val reportAnalysis: ReportAnalysis,
    private val exchanges: AiExchangeLog,
    private val photos: PhotoBytes,
) {
    /**
     * @param body le corps, avec un `%1$s` à la place des lignes.
     * @return `false` quand aucune application de messagerie n'a répondu.
     */
    suspend fun report(draft: EntryDraft, photo: PhotoFile?, subject: String, body: String): Boolean {
        // Le dernier echange : `firstOrNull`, car le journal va du plus recent au plus
        // ancien.
        val exchange = runCatching { exchanges.observe().first().firstOrNull() }.getOrNull()
        val bytes = photo?.let { runCatching { photos.of(it) }.getOrNull() }

        return reportAnalysis(
            subject = subject,
            description = body.format(draft.describe()),
            exchange = exchange,
            photo = bytes,
        )
    }
}

/** Les lignes telles que l'ecran les montre : un nom, une quantite, une energie. */
private fun EntryDraft.describe(): String = lines.joinToString(separator = "\n") { line ->
    "- ${line.name} : ${line.quantity} ${line.unit}, ${line.values.kcal ?: "?"} kcal"
}
