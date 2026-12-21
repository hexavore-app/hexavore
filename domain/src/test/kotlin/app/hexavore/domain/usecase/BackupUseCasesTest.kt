package app.hexavore.domain.usecase

import app.hexavore.core.testing.FixedClock
import app.hexavore.core.testing.InMemoryBackupTarget
import app.hexavore.core.testing.InMemoryDiaryRepository
import app.hexavore.core.testing.InMemoryDishPhotos
import app.hexavore.core.testing.InMemoryGoals
import app.hexavore.core.testing.InMemoryProgressStore
import app.hexavore.domain.backup.BACKUP_ROTATION
import app.hexavore.domain.backup.Snapshot
import app.hexavore.domain.backup.SnapshotArchive
import app.hexavore.domain.backup.SnapshotCodec
import app.hexavore.domain.backup.SnapshotRead
import app.hexavore.domain.backup.SnapshotStore
import app.hexavore.domain.backup.StoredPreferences
import app.hexavore.domain.diary.Dish
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.EntryId
import app.hexavore.domain.diary.EntrySource
import app.hexavore.domain.diary.FoodEntry
import app.hexavore.domain.nutrition.Macros
import app.hexavore.domain.profile.WeightEntry
import app.hexavore.domain.progress.Badge
import app.hexavore.domain.progress.JOURNAL_WINDOW_DAYS
import app.hexavore.domain.progress.Points
import app.hexavore.domain.progress.StoredProgress
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * La sauvegarde vue du domaine : l'**ordre des gestes** (rotation, copie de sécurité,
 * effacement), pas le format.
 */
class BackupUseCasesTest {
    private val store = FakeSnapshotStore()
    private val codec = FakeCodec()
    private val cible = InMemoryBackupTarget()
    private val securite = InMemoryBackupTarget()

    // --- Ecrire ---------------------------------------------------------------------

    @Test
    fun `une sauvegarde ecrit un fichier`() = runTest {
        val ecrit = createBackup()(cible)

        assertTrue(ecrit.isSuccess)
        assertEquals(1, cible.names.size)
    }

    @Test
    fun `la rotation garde les cinq plus recents`() = runTest {
        repeat(7) { jour -> createBackup(LUNDI.plusDays(jour.toLong()))(cible) }

        assertEquals(BACKUP_ROTATION, cible.names.size)
        assertEquals(LUNDI.plusDays(6), cible.list().first().createdAt.jour())
        assertEquals(LUNDI.plusDays(2), cible.list().last().createdAt.jour())
    }

    @Test
    fun `la copie de securite n en garde qu une`() = runTest {
        repeat(3) { jour -> createBackup(LUNDI.plusDays(jour.toLong()))(securite, keep = 1) }

        assertEquals(1, securite.names.size)
        assertEquals(LUNDI.plusDays(2), securite.list().single().createdAt.jour())
    }

    @Test
    fun `une cible qui refuse ne fait pas tomber l appelant`() = runTest {
        cible.failing = true

        assertTrue(createBackup()(cible).isFailure, "une cible pleine ou absente est un resultat, pas un plantage")
    }

    @Test
    fun `une ecriture qui echoue ne supprime rien`() = runTest {
        // La rotation vient apres l'ecriture.
        repeat(BACKUP_ROTATION) { jour -> createBackup(LUNDI.plusDays(jour.toLong()))(cible) }
        cible.failing = true

        createBackup(LUNDI.plusDays(9))(cible)

        assertEquals(BACKUP_ROTATION, cible.names.size)
    }

    // --- Restaurer ---------------------------------------------------------------------

    @Test
    fun `restaurer remplace tout le contenu`() = runTest {
        val resultat = restoreArchive()(FICHIER.inputStream())

        assertEquals(RestoreOutcome.Restored(0), resultat)
        assertEquals(RESTAURE, store.content)
    }

    @Test
    fun `restaurer prend une copie de securite avant d ecraser`() = runTest {
        restoreArchive()(FICHIER.inputStream())

        assertEquals(1, securite.names.size)
    }

    @Test
    fun `restaurer repose les points sur le journal lu, pas sur le plancher du fichier`() = runTest {
        val lu = RESTAURE.copy(dishes = listOf(plat(LUNDI)), progress = StoredProgress(points = 5_000))

        restoreArchive(FakeCodec(SnapshotRead.Readable(lu)))(FICHIER.inputStream())

        assertEquals(Points.PER_DISH.toLong(), checkNotNull(store.content).progress.points)
    }

    @Test
    fun `restaurer garde paliers, etat et meilleures series, et compte la recompense des recuperes`() = runTest {
        val lu = RESTAURE.copy(
            dishes = listOf(plat(LUNDI)),
            progress = StoredProgress(
                points = 5_000,
                bestStreak = 12,
                unlocked = mapOf(Badge.STREAK_3 to LUNDI, Badge.STREAK_7 to LUNDI),
                unclaimed = setOf(Badge.STREAK_7),
            ),
        )

        restoreArchive(FakeCodec(SnapshotRead.Readable(lu)))(FICHIER.inputStream())

        val progress = checkNotNull(store.content).progress
        assertEquals(mapOf(Badge.STREAK_3 to LUNDI, Badge.STREAK_7 to LUNDI), progress.unlocked)
        assertEquals(setOf(Badge.STREAK_7), progress.unclaimed)
        assertEquals(12, progress.bestStreak)
        assertEquals((Points.PER_DISH + Badge.STREAK_3.reward).toLong(), progress.points)
    }

    @Test
    fun `a l import, seuls comptent les plats de la fenetre, sans ceux du tour ni le futur`() = runTest {
        val bord = LUNDI.minusDays(JOURNAL_WINDOW_DAYS)
        val diario = InMemoryDiaryRepository()
        ShowTourSample(diario, FixedClock.atNoon(LUNDI))()
        val tour = diario.observeRange(LUNDI.minusYears(1), LUNDI.plusYears(1)).first()
        val lu = RESTAURE.copy(
            dishes = tour + listOf(plat(LUNDI), plat(bord), plat(bord.minusDays(1)), plat(LUNDI.plusDays(1))),
        )

        restoreArchive(FakeCodec(SnapshotRead.Readable(lu)))(FICHIER.inputStream())

        // Le bord de la fenêtre compte, avec la journée close qu'il ferme ; le reste non.
        assertEquals(
            (2 * Points.PER_DISH + Points.PER_LOGGED_DAY).toLong(),
            checkNotNull(store.content).progress.points,
        )
    }

    @Test
    fun `apres restauration, un plat de plus fait monter les points`() = runTest {
        val lu = RESTAURE.copy(dishes = listOf(plat(LUNDI, "a")), progress = StoredProgress(points = 5_000))
        restoreArchive(FakeCodec(SnapshotRead.Readable(lu)))(FICHIER.inputStream())
        val restauree = checkNotNull(store.content)

        val points = ObserveProgress(
            InMemoryDiaryRepository(restauree.dishes + plat(LUNDI, "b")),
            InMemoryGoals(),
            InMemoryProgressStore(restauree.progress),
            FixedClock.atNoon(LUNDI),
        )().first().points

        assertEquals(2 * Points.PER_DISH.toLong(), points)
    }

    @Test
    fun `un fichier trop recent ne touche a rien`() = runTest {
        codec.read = SnapshotRead.TooRecent(99)

        val resultat = restoreArchive()(FICHIER.inputStream())

        assertEquals(RestoreOutcome.TooRecent(99), resultat)
        assertNull(store.content, "rien n'a ete ecrit")
        assertTrue(securite.names.isEmpty(), "et la copie de securite precedente n'a pas ete consommee")
    }

    @Test
    fun `un fichier illisible ne touche a rien`() = runTest {
        codec.read = SnapshotRead.Unreadable

        assertEquals(RestoreOutcome.Unreadable, restoreArchive()(FICHIER.inputStream()))
        assertNull(store.content)
        assertTrue(securite.names.isEmpty())
    }

    @Test
    fun `une ecriture qui echoue laisse la copie de securite`() = runTest {
        store.failing = true

        assertEquals(RestoreOutcome.Failed, restoreArchive()(FICHIER.inputStream()))
        assertEquals(1, securite.names.size, "c'est elle qui permet de revenir en arriere")
    }

    // --- Effacer ---------------------------------------------------------------------

    @Test
    fun `effacer emporte le contenu et les reglages`() = runTest {
        // Les deux rangements : la base et les preferences (cle, compte, adaptation).
        val reglages = FakeStoredPreferences()
        val photos = InMemoryDishPhotos()
        store.content = RESTAURE

        EraseEverything(store, reglages, photos, securite)()

        assertNull(store.content)
        assertTrue(reglages.erased, "les reglages et les cles partent avec le journal")
        assertTrue(photos.photos.isEmpty(), "les photos sont le troisieme rangement, et elles partent aussi")
    }

    @Test
    fun `effacer ne touche pas aux sauvegardes`() = runTest {
        // Les fichiers ranges ailleurs par l'utilisateur restent.
        createBackup()(cible)

        EraseEverything(store, FakeStoredPreferences(), InMemoryDishPhotos(), securite)()

        assertEquals(1, cible.names.size)
    }

    @Test
    fun `effacer emporte la copie de securite`() = runTest {
        // La copie de securite interne part aussi.
        store.content = RESTAURE
        restoreArchive()(FICHIER.inputStream())

        EraseEverything(store, FakeStoredPreferences(), InMemoryDishPhotos(), securite)()

        assertTrue(securite.names.isEmpty())
    }

    // --- Revenir en arriere ----------------------------------------------------------

    @Test
    fun `sans copie de securite, il n y a rien a defaire`() = runTest {
        store.content = RESTAURE

        assertNull(undoRestore().available())
        assertEquals(RestoreOutcome.Unreadable, undoRestore()())
        assertEquals(RESTAURE, store.content, "rien n'a ete touche")
    }

    @Test
    fun `revenir en arriere remet l etat d avant la restauration`() = runTest {
        // La copie existait, et la boite la promettait : aucun ecran ne la relisait.
        store.content = AVANT
        restoreArchive()(FICHIER.inputStream())
        codec.read = SnapshotRead.Readable(AVANT)

        assertEquals(RestoreOutcome.Restored(0), undoRestore()())
        assertEquals(AVANT, store.content)
    }

    @Test
    fun `revenir en arriere garde l etat quitte en copie`() = runTest {
        // Le retour se defait comme il s'est fait : se tromper de geste ne perd rien.
        store.content = AVANT
        restoreArchive()(FICHIER.inputStream())
        codec.read = SnapshotRead.Readable(AVANT)

        undoRestore()()

        assertEquals(RESTAURE, codec.encoded, "c'est l'etat qu'on quitte qui devient la copie")
        assertEquals(1, securite.names.size, "et il n'y en a toujours qu'une")
    }

    @Test
    fun `une copie qui ne s ecrit pas empeche de revenir en arriere`() = runTest {
        // Remplacer l'etat present sans en garder trace serait le perdre pour de bon.
        store.content = AVANT
        restoreArchive()(FICHIER.inputStream())
        codec.read = SnapshotRead.Readable(AVANT)
        securite.failing = true

        assertEquals(RestoreOutcome.Failed, undoRestore()())
        assertEquals(RESTAURE, store.content)
    }

    // --- Exporter --------------------------------------------------------------------

    @Test
    fun `exporter encode ce qui vient d etre capture`() = runTest {
        store.content = RESTAURE

        val octets = ExportBackup(store, codec)()

        assertEquals(RESTAURE, codec.encoded, "les octets doivent decrire l'instant de la capture")
        assertEquals(FICHIER.decodeToString(), octets.decodeToString(), "et c'est le codec qui les produit")
    }

    @Test
    fun `exporter ne touche a rien`() = runTest {
        // Un export rend des octets et ne range rien.
        store.content = RESTAURE

        ExportBackup(store, codec)()

        assertTrue(cible.names.isEmpty(), "un export par fichier n'ecrit dans aucune cible")
    }

    private fun createBackup(jour: LocalDate = LUNDI) =
        CreateBackup(ExportBackup(store, codec), FixedClock.atNoon(jour))

    private fun restoreArchive(lu: SnapshotCodec = codec) =
        RestoreArchive(store, FakeArchive(lu), createBackup(), securite, FixedClock.atNoon(LUNDI))

    /** Un plat d'une seule ligne, sans macros : seuls comptent sa date et son identifiant. */
    private fun plat(jour: LocalDate, id: String = "plat-$jour"): Dish = Dish(
        id = DishId(id),
        date = jour,
        source = EntrySource.MANUAL,
        loggedAt = jour.atTime(12, 0).toInstant(ZoneOffset.UTC),
        entries = listOf(
            FoodEntry(
                id = EntryId("ligne-$id"),
                dishId = DishId(id),
                displayName = "Aliment",
                quantity = 100.0,
                unit = "g",
                grams = 100.0,
                macros = Macros(0.0, 0.0, 0.0, 0.0, 0.0, 0.0),
            ),
        ),
    )

    private fun undoRestore() = UndoRestore(store, codec, createBackup(), securite)

    /** Une archive réduite au cas d'usage ; le zip est éprouvé dans `:data:backup`. */
    private class FakeArchive(private val codec: SnapshotCodec) : SnapshotArchive {
        override suspend fun write(snapshot: Snapshot, sink: OutputStream): Long {
            val bytes = codec.encode(snapshot)
            sink.write(bytes)
            return bytes.size.toLong()
        }

        override suspend fun read(source: InputStream): SnapshotRead = codec.decode(source.readBytes())
    }

    /** Le second rangement, reduit a la seule question que le cas d'usage lui pose. */
    private class FakeStoredPreferences : StoredPreferences {
        var erased = false

        override suspend fun erase() {
            erased = true
        }
    }

    private fun Instant.jour(): LocalDate = atZone(java.time.ZoneId.of("Europe/Paris")).toLocalDate()

    /** Un magasin qui retient ce qu'on lui écrit, et qui sait refuser. */
    private class FakeSnapshotStore(var failing: Boolean = false) : SnapshotStore {
        var content: Snapshot? = null

        override suspend fun capture(): Snapshot = content ?: VIDE

        override suspend fun replace(snapshot: Snapshot) {
            check(!failing) { "l'ecriture a echoue" }
            content = snapshot
        }

        override suspend fun erase() {
            content = null
        }
    }

    /** Un codec qui ne code rien : ce qui se juge ici est l'ordre des gestes. */
    /**
     * Retient ce qu'on lui donne a encoder, pour que comparer les octets veuille dire
     * quelque chose.
     */
    private class FakeCodec(var read: SnapshotRead = SnapshotRead.Readable(RESTAURE)) : SnapshotCodec {
        var encoded: Snapshot? = null

        override suspend fun encode(snapshot: Snapshot): ByteArray {
            encoded = snapshot
            return FICHIER
        }

        override suspend fun decode(bytes: ByteArray): SnapshotRead = read
    }

    private companion object {
        val LUNDI: LocalDate = LocalDate.of(2026, 8, 17)
        val MAINTENANT: Instant = Instant.parse("2026-08-17T10:00:00Z")
        val FICHIER = "peu importe".toByteArray()

        val VIDE = Snapshot(exportedAt = MAINTENANT, appVersion = "0.4")

        /** Ce que l'appareil portait avant qu'on y restaure le mauvais fichier. */
        val AVANT = Snapshot(
            exportedAt = MAINTENANT,
            appVersion = "0.4",
            weights = listOf(WeightEntry(LUNDI, 79.0)),
        )
        val RESTAURE = Snapshot(
            exportedAt = MAINTENANT,
            appVersion = "0.4",
            weights = listOf(WeightEntry(LUNDI, 88.4)),
        )
    }
}
