package app.hexavore.core.testing

import app.hexavore.domain.report.Report
import app.hexavore.domain.report.ReportSender

/**
 * Un destinataire de rapports qui garde ce qu'on lui propose.
 *
 * @param accepts ce que [propose] rend ; `false` simule un téléphone sans application de
 *   courriel.
 */
class RecordedReports(private val accepts: Boolean = true) : ReportSender {
    private val sent = mutableListOf<Report>()

    /** Les rapports proposés, dans l'ordre. */
    val proposed: List<Report> get() = sent.toList()

    /** Le dernier, qui est ce que l'écran vient de demander. */
    val last: Report? get() = sent.lastOrNull()

    override suspend fun propose(report: Report): Boolean {
        sent += report
        return accepts
    }
}
