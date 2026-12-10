package app.hexavore.integration.reports

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.report.REPORT_ADDRESS
import app.hexavore.domain.report.Report
import app.hexavore.domain.report.ReportSender
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Ouvre le courriel prérempli. `ACTION_SEND` porte les pièces jointes (dont la photo), pas
 * `mailto:`. Le fournisseur ne partage que `cache/reports/`, vidé avant chaque rapport.
 */
@Singleton
class MailReports @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchers: DispatcherProvider,
) : ReportSender {
    override suspend fun propose(report: Report): Boolean = withContext(dispatchers.io) {
        val attachments = runCatching { write(report) }.getOrDefault(emptyList())

        val intent = Intent(if (attachments.isEmpty()) Intent.ACTION_SENDTO else Intent.ACTION_SEND).apply {
            putExtra(Intent.EXTRA_EMAIL, arrayOf(REPORT_ADDRESS))
            putExtra(Intent.EXTRA_SUBJECT, report.subject)
            putExtra(Intent.EXTRA_TEXT, report.body)
            if (attachments.isEmpty()) {
                // Sans piece jointe, `mailto:` designe un client de courriel.
                data = Uri.parse("mailto:$REPORT_ADDRESS")
            } else {
                type = MIME_EMAIL
                putExtra(Intent.EXTRA_STREAM, attachments.first())
                if (attachments.size > 1) {
                    action = Intent.ACTION_SEND_MULTIPLE
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(attachments))
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            // Depuis un contexte d'application, ce drapeau est obligatoire.
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        runCatching { context.startActivity(intent) }.isSuccess
    }

    /** Écrit les pièces jointes dans le cache du module, et rend leurs adresses. */
    private fun write(report: Report): List<Uri> {
        val folder = File(context.cacheDir, DIRECTORY).apply {
            deleteRecursively()
            mkdirs()
        }
        val authority = context.packageName + PROVIDER_SUFFIX

        return report.attachments.map { attachment ->
            val file = File(folder, attachment.name).apply { writeBytes(attachment.bytes) }
            FileProvider.getUriForFile(context, authority, file)
        }
    }

    private companion object {
        const val DIRECTORY = "reports"

        /** L'autorite derive de l'applicationId : deux variantes cote a cote ne se disputent rien. */
        const val PROVIDER_SUFFIX = ".reports"

        /** Le type qui designe un courriel, et que les clients declarent. */
        const val MIME_EMAIL = "message/rfc822"
    }
}
