package app.hexavore

import android.app.Instrumentation
import android.os.SystemClock
import android.view.MotionEvent
import android.view.accessibility.AccessibilityWindowInfo
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import org.junit.Assert.fail

/**
 * Ce que l'écran montre et ce qu'on lui fait, commun aux tests de parcours.
 * [attendLaDisparition] est la seule preuve qu'un geste a porté : sous le voile du tour,
 * l'accueil est déjà là.
 */
internal class Ecran(private val instrumentation: Instrumentation) {
    private val device: UiDevice get() = UiDevice.getInstance(instrumentation)

    fun texte(id: Int): String = instrumentation.targetContext.getString(id)

    /**
     * Tout ce que l'écran porte : textes, puis descriptions. Chercher et raconter lisent la
     * même chose (`By.textContains` ne retrouve pas tout ce que Compose porte). Chaque
     * lecture est protégée.
     */
    private fun libelles(): List<String> {
        val tout = Regex(".+").toPattern()
        return runCatching {
            device.findObjects(By.text(tout)).mapNotNull { runCatching { it.text }.getOrNull() } +
                device.findObjects(By.desc(tout)).mapNotNull { runCatching { it.contentDescription }.getOrNull() }
        }.getOrDefault(emptyList())
    }

    /** Ce libellé est-il à l'écran **à l'instant** ? Sans attendre, pour pouvoir le nier. */
    fun estLa(libelle: String): Boolean = libelles().any { it.contains(libelle) }

    /** Le libellé paraît-il, en texte ou en description ? */
    fun voit(libelle: String): Boolean {
        if (estLa(libelle)) return true
        device.waitForIdle(PAS_MS)
        return estLa(libelle)
    }

    fun attend(id: Int) = attendLeLibelle(texte(id))

    /**
     * Attend un libellé, en nombre d'essais, et échoue en nommant ce qu'il y avait. On
     * regarde d'abord : `UiDevice.wait` veut une fenêtre au repos, que le tour n'offre pas.
     */
    fun attendLeLibelle(libelle: String) {
        repeat(ESSAIS) { if (voit(libelle)) return }
        fail("L'ecran n'a jamais montre : $libelle" + System.lineSeparator() + "Il montrait : " + ceQuOnVoit())
    }

    fun attendLaDisparition(id: Int) = attendLaDisparitionDuLibelle(texte(id))

    /** Attend qu'un libellé s'en aille : sans cela, un geste avalé se lit comme reçu. */
    fun attendLaDisparitionDuLibelle(libelle: String) {
        repeat(ESSAIS) {
            if (!estLa(libelle)) return
            device.waitForIdle(PAS_MS)
        }
        fail(
            "Toujours a l'ecran apres $ESSAIS essais : $libelle" + System.lineSeparator() +
                "Il montrait : " + ceQuOnVoit(),
        )
    }

    /** Cherche puis clique, et recommence si la cible a bougé. */
    fun clique(libelle: String) {
        repeat(ESSAIS) {
            val cible = trouve(libelle)
            if (cible != null && runCatching { cible.click() }.isSuccess) return
            device.waitForIdle(PAS_MS)
        }
        fail("Jamais cliquable : $libelle" + System.lineSeparator() + "Il montrait : " + ceQuOnVoit())
    }

    /**
     * Appuie comme un doigt : avec au moins un `ACTION_MOVE`. Un clic de souris n'en a
     * aucun, et un parent qui consomme les mouvements n'annule que le geste du doigt.
     * `sendPointerSync`, pour que la forme du geste soit voulue.
     */
    fun appuieCommeUnDoigt(libelle: String) {
        val cible = requireNotNull(trouve(libelle)) {
            "Introuvable : $libelle" + System.lineSeparator() + "Il montrait : " + ceQuOnVoit()
        }
        val point = cible.visibleBounds
        appuie(point.centerX().toFloat(), point.centerY().toFloat())
        device.waitForIdle(PAS_MS)
    }

    private fun appuie(x: Float, y: Float) {
        // La base de temps que `MotionEvent` exige.
        val depart = SystemClock.uptimeMillis()

        fun geste(action: Int, decalage: Float, apres: Long): MotionEvent =
            MotionEvent.obtain(depart, depart + apres, action, x + decalage, y + decalage, 0)

        listOf(
            geste(MotionEvent.ACTION_DOWN, 0f, 0),
            geste(MotionEvent.ACTION_MOVE, TREMBLEMENT, 1),
            geste(MotionEvent.ACTION_UP, TREMBLEMENT, 2),
        ).forEach { evenement ->
            runCatching { instrumentation.sendPointerSync(evenement) }
            evenement.recycle()
        }
    }

    /** Le rectangle qu'occupe ce libellé, ou `null` s'il n'est pas là. */
    fun cadre(libelle: String): android.graphics.Rect? = trouve(libelle)?.visibleBounds

    /**
     * Les champs de saisie, par leur classe, dans l'ordre de l'arbre : l'appelant compte ce
     * qu'il reçoit.
     */
    fun champsDeSaisie(): List<UiObject2> = device.findObjects(By.clazz(SAISIE))

    val hauteurEcran: Int get() = device.displayHeight

    val largeurEcran: Int get() = device.displayWidth

    /** Referme le clavier, et seulement s'il est ouvert. */
    fun fermeLeClavier() {
        val ouvert = instrumentation.uiAutomation.windows.any {
            it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD
        }
        if (ouvert) {
            device.pressBack()
            device.waitForIdle(PAS_MS)
        }
    }

    fun seRepose() = device.waitForIdle(REPOS_MS)

    fun revientEnArriere() {
        device.pressBack()
        device.waitForIdle(PAS_MS)
    }

    /** Ce que l'écran porte, pour dire où le test s'est arrêté. */
    fun ceQuOnVoit(): String = libelles().distinct().joinToString(separator = " | ").take(EXTRAIT)

    /** Le nœud qui porte ce libellé, lu comme [libelles]. */
    private fun trouve(libelle: String): UiObject2? {
        val tout = Regex(".+").toPattern()
        fun porte(valeur: String?) = valeur?.contains(libelle) == true
        return device.findObjects(By.text(tout))
            .firstOrNull { porte(runCatching { it.text }.getOrNull()) }
            ?: device.findObjects(By.desc(tout))
                .firstOrNull { porte(runCatching { it.contentDescription }.getOrNull()) }
    }

    internal companion object {
        /** Vingt essais d'une demi-seconde : vingt secondes par recherche. */
        const val ESSAIS = 20
        const val PAS_MS = 500L

        /** Le temps qu'on laisse a un ecran qui se compose avant d'y toucher. */
        const val REPOS_MS = 1_500L

        /** Un pixel : sous le seuil de glissement de Compose. */
        const val TREMBLEMENT = 1f

        /** Ce qu'un champ de saisie Compose annonce a l'arbre d'accessibilite. */
        const val SAISIE = "android.widget.EditText"

        const val EXTRAIT = 1_200
    }
}
