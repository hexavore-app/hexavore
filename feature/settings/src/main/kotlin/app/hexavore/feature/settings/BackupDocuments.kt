package app.hexavore.feature.settings

import android.content.Context
import android.net.Uri
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate

/**
 * Un document choisi par l'utilisateur vers des octets, par le Storage Access Framework,
 * sans permission de stockage. Pas un `BackupTarget` : un document par geste.
 */
internal fun readDocument(context: Context, uri: Uri): InputStream? =
    runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()

/**
 * Ouvre le document en écriture, ou `null`. `truncate` : sinon la queue d'un document plus
 * grand survit derrière l'archive.
 */
internal fun writeDocument(context: Context, uri: Uri): OutputStream? =
    runCatching { context.contentResolver.openOutputStream(uri, "wt") }.getOrNull()

/**
 * Le nom proposé, daté du jour. `.zip` : les photos voyagent avec le journal, qui garde son
 * nom à l'intérieur.
 */
internal fun backupFileName(today: LocalDate): String = "hexavore-$today.zip"
