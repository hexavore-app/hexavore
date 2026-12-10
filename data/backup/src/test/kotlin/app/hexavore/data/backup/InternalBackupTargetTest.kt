package app.hexavore.data.backup

import app.hexavore.core.testing.TestDispatchers
import app.hexavore.domain.backup.BackupFileId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.time.Instant

/**
 * `BackupTarget` sur de vrais fichiers. L'ordre compte le plus : la rotation supprime ce
 * qui dépasse.
 */
class InternalBackupTargetTest {
    @TempDir
    lateinit var repertoire: File

    private val cible by lazy { InternalBackupTarget(repertoire, TestDispatchers(Dispatchers.IO)) }

    @Test
    fun `un repertoire absent n est pas une erreur`() = runBlocking {
        assertEquals(emptyList<Any>(), InternalBackupTarget(File(repertoire, "jamais"), dispatchers).list())
    }

    @Test
    fun `ce qui est ecrit se relit octet pour octet`() = runBlocking {
        val ecrit = cible.write(CONTENU, LUNDI)

        assertArrayEquals(CONTENU, cible.read(ecrit.id))
    }

    @Test
    fun `un fichier disparu se lit comme absent`() = runBlocking {
        assertNull(cible.read(BackupFileId("hexavore-jamais-ecrit.json.gz")))
    }

    @Test
    fun `les fichiers sortent du plus recent au plus ancien`() = runBlocking {
        cible.write(CONTENU, LUNDI)
        cible.write(CONTENU, LUNDI.plusSeconds(JOUR))
        cible.write(CONTENU, LUNDI.minusSeconds(JOUR))

        val dates = cible.list().map { it.createdAt }

        assertEquals(dates.sortedDescending(), dates, "c'est l'ordre que la rotation suppose")
    }

    @Test
    fun `supprimer retire vraiment le fichier`() = runBlocking {
        val ecrit = cible.write(CONTENU, LUNDI)

        cible.delete(ecrit.id)

        assertEquals(emptyList<Any>(), cible.list())
    }

    @Test
    fun `le nom porte la date, sans deux-points`() = runBlocking {
        // Pas de deux-points dans le nom.
        val ecrit = cible.write(CONTENU, LUNDI)

        assertEquals("hexavore-2026-08-17T10-00-00.json.gz", ecrit.name)
        assertTrue(':' !in ecrit.name)
    }

    @Test
    fun `l ordre des noms est l ordre du temps`() = runBlocking {
        // Le nom dit la date.
        cible.write(CONTENU, LUNDI)
        cible.write(CONTENU, LUNDI.plusSeconds(JOUR))

        val noms = cible.list().map { it.name }

        assertEquals(noms.sortedDescending(), noms)
    }

    @Test
    fun `la taille annoncee est celle du fichier`() = runBlocking {
        assertEquals(CONTENU.size.toLong(), cible.write(CONTENU, LUNDI).sizeBytes)
    }

    private val dispatchers = TestDispatchers(Dispatchers.IO)

    private companion object {
        val LUNDI: Instant = Instant.parse("2026-08-17T10:00:00Z")
        const val JOUR = 86_400L
        val CONTENU = byteArrayOf(1, 2, 3, 4, 5)
    }
}
