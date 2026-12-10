package app.hexavore.integration.reports

import android.content.Context
import android.os.Build
import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.report.CrashReports
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import javax.inject.Inject
import javax.inject.Singleton

/**
 * La trace du dernier plantage, dans un fichier : on l'écrit depuis un processus qui meurt.
 * Une seule trace, la plus récente.
 */
@Singleton
class FileCrashReports @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchers: DispatcherProvider,
) : CrashReports {
    private val file: File get() = File(context.cacheDir, FILE_NAME)

    override suspend fun pending(): String? = withContext(dispatchers.io) {
        runCatching { file.takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() } }.getOrNull()
    }

    override suspend fun clear() = withContext(dispatchers.io) {
        runCatching { file.delete() }
        Unit
    }

    /** Note le plantage, sans suspendre ni échouer : on est sur le fil qui meurt. */
    fun record(thread: Thread, error: Throwable) {
        runCatching {
            val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }
            file.writeText(
                """
                |Hexavore ${BuildConfig.VERSION_LABEL}
                |Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})
                |${Build.MANUFACTURER} ${Build.MODEL}
                |Fil : ${thread.name}
                |
                |$trace
                """.trimMargin(),
            )
        }
    }

    private companion object {
        const val FILE_NAME = "dernier-plantage.txt"
    }
}
