package app.hexavore.data.backup

import app.hexavore.domain.backup.SNAPSHOT_FORMAT_VERSION
import app.hexavore.domain.backup.Snapshot
import app.hexavore.domain.backup.SnapshotCodec
import app.hexavore.domain.backup.SnapshotRead
import app.hexavore.domain.concurrency.DispatcherProvider
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Du JSON indenté, compressé en gzip : lisible et réparable à la main après `gunzip`, et
 * moins de cent kilo-octets pour un an de journal.
 */
@Singleton
class JsonSnapshotCodec @Inject constructor(private val dispatchers: DispatcherProvider) : SnapshotCodec {
    private val json = Json {
        prettyPrint = true
        // Les champs inconnus d'une version plus recente sont ignores, pas bloquants.
        ignoreUnknownKeys = true
        // Les defauts sont ecrits : le fichier montre tout ce qu'il contient.
        encodeDefaults = true
    }

    override suspend fun encode(snapshot: Snapshot): ByteArray = withContext(dispatchers.io) {
        gzip(json.encodeToString(SnapshotDto.serializer(), snapshot.toDto()).toByteArray())
    }

    override suspend fun decode(bytes: ByteArray): SnapshotRead = withContext(dispatchers.io) {
        runCatching { read(gunzip(bytes)) }.getOrDefault(SnapshotRead.Unreadable)
    }

    /**
     * La version d'abord : un fichier trop récent est refusé, au lieu d'en importer la
     * moitié par `ignoreUnknownKeys`.
     */
    private fun read(text: String): SnapshotRead {
        val version = (json.parseToJsonElement(text) as JsonObject)
            .getValue(FORMAT_VERSION)
            .jsonPrimitive
            .int

        return if (version > SNAPSHOT_FORMAT_VERSION) {
            SnapshotRead.TooRecent(version)
        } else {
            SnapshotRead.Readable(json.decodeFromString(SnapshotDto.serializer(), migrate(text, version)).toDomain())
        }
    }
}

/**
 * La chaîne de migrations `v1 → v2 → …`, vide tant qu'il n'existe qu'un format. Chaque
 * étape rend le texte de la version suivante.
 */
private fun migrate(text: String, from: Int): String =
    (from until SNAPSHOT_FORMAT_VERSION).fold(text) { current, version -> MIGRATIONS.getValue(version)(current) }

private val MIGRATIONS: Map<Int, (String) -> String> = emptyMap()

private const val FORMAT_VERSION = "formatVersion"

private fun gzip(bytes: ByteArray): ByteArray = ByteArrayOutputStream().also { out ->
    GZIPOutputStream(out).use { it.write(bytes) }
}.toByteArray()

private fun gunzip(bytes: ByteArray): String = GZIPInputStream(bytes.inputStream()).use { it.readBytes() }
    .toString(Charsets.UTF_8)
