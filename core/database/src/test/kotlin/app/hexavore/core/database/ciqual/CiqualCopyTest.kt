package app.hexavore.core.database.ciqual

import androidx.test.core.app.ApplicationProvider
import app.hexavore.core.database.ROBOLECTRIC_SDK
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * La copie du catalogue se refait quand le fichier est vide : SQLite ouvre un fichier de
 * zéro octet comme une base vide, et la recherche restait morte (vu sous Android 11).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [ROBOLECTRIC_SDK])
class CiqualCopyTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test
    fun `une copie vide se refait au lieu de condamner la recherche`() {
        val copie = File(context.filesDir, FICHIER)
        copie.parentFile?.mkdirs()
        copie.writeBytes(ByteArray(0))

        val trouve = CiqualDatabase(context).browse(
            categories = setOf(RAYON),
            limit = LIMITE,
            language = LANGUE,
        )

        assertTrue("Le fichier vide n'a pas ete remplace.", copie.length() > 0)
        assertTrue("Le catalogue recopie ne rend rien.", trouve.isNotEmpty())
    }

    @Test
    fun `une premiere ouverture copie le catalogue`() {
        File(context.filesDir, FICHIER).delete()

        val trouve = CiqualDatabase(context).browse(
            categories = setOf(RAYON),
            limit = LIMITE,
            language = LANGUE,
        )

        assertTrue("Rien n'a ete copie depuis les assets.", trouve.isNotEmpty())
    }

    private companion object {
        /** Ecrit en dur : le test affirme le nom, il ne l'emprunte pas. */
        const val FICHIER = "ciqual-2025-11-03-r8.db"

        /** Un rayon qui existe dans toutes les editions, pour feuilleter sans chercher. */
        const val RAYON = "FRUITS"
        const val LANGUE = "fr"
        const val LIMITE = 5
    }
}
