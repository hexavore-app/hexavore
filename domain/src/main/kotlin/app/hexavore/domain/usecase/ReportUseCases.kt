package app.hexavore.domain.usecase

import app.hexavore.domain.ai.AiExchange
import app.hexavore.domain.report.Attachment
import app.hexavore.domain.report.CrashReports
import app.hexavore.domain.report.Report
import app.hexavore.domain.report.ReportSender

/** Propose d'envoyer la trace du dernier plantage, et l'oublie dans tous les cas. */
class ReportCrash(private val crashes: CrashReports, private val sender: ReportSender) {
    /** @return `true` si une trace attendait et qu'un courriel a pu s'ouvrir. */
    suspend operator fun invoke(subject: String, intro: String): Boolean {
        val trace = crashes.pending() ?: return false
        crashes.clear()

        return sender.propose(
            Report(
                subject = subject,
                // La trace dans le corps et non en piece jointe : on lit ce qu'on envoie.
                body = intro + "\n\n" + trace,
            ),
        )
    }
}

/**
 * Propose de signaler une proposition d'IA incorrecte, avec l'échange (requête et réponse)
 * et la photo. Ni la clé d'API, retirée par l'intercepteur avant que l'échange soit noté,
 * ni le journal.
 */
class ReportAnalysis(private val sender: ReportSender) {
    /**
     * @param exchange le dernier échange, ou `null` : le rapport part quand même, avec la
     *   photo et ce que l'écran affiche.
     */
    suspend operator fun invoke(
        subject: String,
        description: String,
        exchange: AiExchange?,
        photo: ByteArray?,
    ): Boolean {
        val attachments = buildList {
            exchange?.let {
                add(Attachment(name = "echange.txt", mimeType = "text/plain", bytes = it.transcript()))
            }
            photo?.let { add(Attachment(name = "assiette.jpg", mimeType = "image/jpeg", bytes = it)) }
        }

        return sender.propose(Report(subject = subject, body = description, attachments = attachments))
    }
}

/** L'échange mis à plat pour être lu : requête, puis réponse. */
private fun AiExchange.transcript(): ByteArray = buildString {
    appendLine(endpoint)
    appendLine("HTTP $status")
    appendLine()
    appendLine("--- requete ---")
    appendLine(request)
    appendLine()
    appendLine("--- reponse ---")
    append(response)
}.toByteArray()
