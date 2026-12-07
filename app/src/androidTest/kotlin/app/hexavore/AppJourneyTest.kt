package app.hexavore

import android.view.accessibility.AccessibilityWindowInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import app.hexavore.domain.goal.DailyGoal
import app.hexavore.domain.goal.Goal
import app.hexavore.domain.goal.GoalId
import app.hexavore.domain.goal.GoalOrigin
import app.hexavore.domain.goal.GoalStrategy
import app.hexavore.domain.profile.Activity
import app.hexavore.domain.profile.Sex
import app.hexavore.domain.profile.UserProfile
import app.hexavore.domain.profile.WeeklySessions
import app.hexavore.domain.profile.WorkActivity
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern
import app.hexavore.feature.entry.R as EntryStrings
import app.hexavore.feature.home.R as HomeStrings
import app.hexavore.feature.search.R as SearchStrings
import app.hexavore.feature.settings.R as SettingsStrings

/**
 * Chaque écran s'ouvre, sur la version d'Android de l'appareil : une panne de version ne se
 * voit qu'ainsi. Ni mise en page ni chiffres. UiAutomator, qui voit toutes les fenêtres (la
 * feuille du « + » en est une). Le vrai graphe, profil et objectif écrits avant chaque test
 * pour sauter l'onboarding ([StartDestinationViewModel]).
 */
@RunWith(AndroidJUnit4::class)
class AppJourneyTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private val device: UiDevice get() = UiDevice.getInstance(instrumentation)

    private val graph: JourneyGraph
        get() = EntryPointAccessors.fromApplication(context.applicationContext, JourneyGraph::class.java)

    @Before
    fun unProfilExiste() = runBlocking {
        val aujourdHui = graph.clock().today()
        graph.profiles().save(
            UserProfile(
                birthDate = aujourdHui.minusYears(AGE),
                sex = Sex.UNSPECIFIED,
                heightCm = TAILLE_CM,
                activity = Activity(WorkActivity.DESK, WeeklySessions(SEANCES)),
            ),
        )
        // En dur : ce test ne juge pas la formule.
        graph.goals().replace(
            Goal(
                id = GoalId(graph.ids().next()),
                startedAt = aujourdHui,
                origin = GoalOrigin.CALCULATED,
                strategy = GoalStrategy.MAINTAIN,
                daily = DailyGoal(
                    kcal = KCAL,
                    protein = PROTEINES,
                    carbs = GLUCIDES,
                    sugars = SUCRES,
                    fat = LIPIDES,
                    fiber = FIBRES,
                ),
            ),
        )
    }

    @Test
    fun l_accueil_s_ouvre() {
        ouvreLAccueil()
    }

    @Test
    fun le_menu_d_ajout_s_ouvre() {
        ouvreLAccueil()
        ouvreLeMenuDAjout()
        attend(HomeStrings.string.home_scan)
        attend(HomeStrings.string.home_add_by_hand)
        attend(SearchStrings.string.search_favorites)
    }

    @Test
    fun la_recherche_s_ouvre() {
        ouvreLAccueil()
        ouvreLaRecherche()
    }

    /** Le premier des deux ecrans qu'un telephone sous Android 11 refusait d'ouvrir. */
    @Test
    fun la_saisie_s_ouvre_depuis_la_recherche() {
        ouvreLAccueil()
        ouvreLaRecherche()
        choisitLePremierAliment()
        attend(EntryStrings.string.entry_title_new)
        attend(EntryStrings.string.entry_save)
    }

    /** Le second : le meme ecran, sur un plat deja ecrit. */
    @Test
    fun l_edition_d_un_plat_s_ouvre() {
        ouvreLAccueil()
        ouvreLaRecherche()
        choisitLePremierAliment()
        attend(EntryStrings.string.entry_save)
        clique(texte(EntryStrings.string.entry_save))
        attend(HomeStrings.string.home_more_ways)

        ouvreLePremierPlat()
        attend(EntryStrings.string.entry_title_edit)
    }

    @Test
    fun les_reglages_s_ouvrent() {
        ouvreLAccueil()
        clique(texte(HomeStrings.string.home_open_profile))
        attend(SettingsStrings.string.settings_title)
    }

    /** Chaque section des reglages s'ouvre. */
    @Test
    fun chaque_section_des_reglages_s_ouvre() {
        ouvreLAccueil()
        clique(texte(HomeStrings.string.home_open_profile))
        attend(SettingsStrings.string.settings_title)

        SECTIONS.forEach { section ->
            val titre = texte(section)
            clique(titre)
            attendLeLibelle(titre)
            device.pressBack()
            attend(SettingsStrings.string.settings_title)
        }
    }

    @Test
    fun le_journal_de_poids_s_ouvre() {
        ouvreLAccueil()
        clique(texte(HomeStrings.string.home_open_weight))
        // Le titre de l'ecran reprend le libelle du bouton.
        attend(HomeStrings.string.home_open_weight)
    }

    @Test
    fun la_progression_s_ouvre() {
        ouvreLAccueil()
        // La derniere phrase de l'anneau ne bouge pas.
        clique(OUVRE_LA_PROGRESSION)
        // La preuve qu'on y est : la barre d'ajout a disparu.
        val barre = By.descContains(texte(HomeStrings.string.home_more_ways))
        val parti = device.wait(Until.gone(barre), ATTENTE_MS)
        assertTrue("L'accueil est reste a l'ecran : la progression ne s'est pas ouverte.", parti ?: false)
    }

    // --- les gestes, nommes comme on les ferait --------------------------------------

    /** Lance l'application et attend le « + » (sans cle d'IA, le champ dit autre chose). */
    private fun ouvreLAccueil() {
        ActivityScenario.launch(MainActivity::class.java)
        // L'ecran, puis plus rien ne le couvre : le tour arrive apres lui.
        attend(HomeStrings.string.home_more_ways)
        congedieLeTour()
        attend(HomeStrings.string.home_more_ways)
    }

    /** Passe le tour guidé s'il se présente : son voile avale les gestes. */
    private fun congedieLeTour() {
        val passer = By.textContains(texte(HomeStrings.string.tour_skip))
        if (device.wait(Until.hasObject(passer), REPOS_MS) == true) {
            device.findObject(passer)?.click()
            device.waitForIdle(REPOS_MS)
        }
    }

    private fun ouvreLeMenuDAjout() = clique(texte(HomeStrings.string.home_more_ways))

    private fun ouvreLaRecherche() {
        ouvreLeMenuDAjout()
        attend(HomeStrings.string.home_add_by_hand)
        clique(texte(HomeStrings.string.home_add_by_hand))
        attend(SearchStrings.string.search_field_label)
    }

    /**
     * Tape deux lettres et prend ce qui remonte, sans nommer d'aliment. Le champ se trouve
     * par sa classe (`EditText`), pas par son étiquette.
     */
    private fun choisitLePremierAliment() {
        val champ = device.wait(Until.findObject(By.clazz(SAISIE)), ATTENTE_MS)
        requireNotNull(champ) { "Le champ de recherche ne repond pas." }.text = LETTRES
        prendLaPremiereLigne()
    }

    /**
     * Fait défiler jusqu'à un plat au milieu de l'écran (ni sous le bandeau ni sous la
     * barre), puis l'ouvre.
     */
    private fun ouvreLePremierPlat() {
        fermeLeClavier()
        // On regarde, puis on deroule.
        repeat(DEROULES) {
            if (cliqueLaLigne(platEnPleinEcran())) return
            // Le tour peut arriver tard : on le congedie quand on n'a rien trouve.
            congedieLeTour()
            glisse()
        }
        fail("Aucun plat n'est venu sous les yeux." + System.lineSeparator() + "Il montrait : " + ceQuOnVoit())
    }

    /**
     * Ouvre la première ligne, jusqu'à ce que l'écran change : les résultats arrivent par
     * vagues.
     */
    private fun prendLaPremiereLigne() {
        attendLeLibelle(ENERGIE)
        attendUneListePosee()
        repeat(ESSAIS) {
            if (cliqueLaLigne(device.findObject(By.text(LIGNE_AVEC_ENERGIE)))) return
            device.waitForIdle(PAS_MS)
        }
        fail("Aucune ligne ne s'est laissee ouvrir." + System.lineSeparator() + "Il montrait : " + ceQuOnVoit())
    }

    /**
     * Attend que la première ligne cesse de changer : deux lectures identiques, pas un
     * délai.
     */
    private fun attendUneListePosee() {
        var precedent: String? = null
        repeat(ESSAIS) {
            val actuel = runCatching { device.findObject(By.text(LIGNE_AVEC_ENERGIE))?.text }.getOrNull()
            if (actuel != null && actuel == precedent) return
            precedent = actuel
            device.waitForIdle(PAS_MS)
        }
    }

    /**
     * Clique le nœud trouvé, pas son parent (sur Android 16, le parent était le conteneur
     * de l'écran).
     */
    private fun cliqueLaLigne(valeur: UiObject2?): Boolean = valeur != null && runCatching { valeur.click() }.isSuccess

    /** Un plat dont le centre tombe entre le bandeau du calendrier et la barre d'ajout. */
    private fun platEnPleinEcran() = device
        .findObjects(By.text(LIGNE_AVEC_ENERGIE))
        .lastOrNull { it.visibleBounds.centerY() in device.displayHeight / 4..device.displayHeight * 7 / 8 }

    /** Referme le clavier s'il est ouvert : un `pressBack()` quitterait l'accueil sinon. */
    private fun fermeLeClavier() {
        val ouvert = instrumentation.uiAutomation.windows.any {
            it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD
        }
        if (ouvert) {
            device.pressBack()
            device.waitForIdle(PAS_MS)
        }
    }

    private fun glisse() {
        device.swipe(
            device.displayWidth / 2,
            device.displayHeight * 3 / 4,
            device.displayWidth / 2,
            device.displayHeight / 4,
            GLISSE_PAS,
        )
        device.waitForIdle(PAS_MS)
    }

    private fun texte(id: Int): String = context.getString(id)

    private fun attend(id: Int) = attendLeLibelle(texte(id))

    /**
     * Le libellé paraît-il, en texte ou en description (une entrée de la feuille fond titre
     * et explication) ?
     */
    private fun voit(libelle: String): Boolean =
        device.wait(Until.hasObject(By.textContains(libelle)), PAS_MS) == true ||
            device.wait(Until.hasObject(By.descContains(libelle)), PAS_MS) == true

    /** Attend un libellé, en nombre d'essais (pas d'horloge), et échoue en le nommant. */
    private fun attendLeLibelle(libelle: String) {
        repeat(ESSAIS) { if (voit(libelle)) return }
        fail("L'ecran n'a jamais montre : $libelle" + System.lineSeparator() + "Il montrait : " + ceQuOnVoit())
    }

    /** Ce que l'écran porte, pour dire où le test s'est arrêté. */
    private fun ceQuOnVoit(): String {
        // Un noeud peut disparaitre entre la liste et la lecture.
        val tout = Regex(".+").toPattern()
        return runCatching {
            device.findObjects(By.text(tout)).mapNotNull { runCatching { it.text }.getOrNull() } +
                device.findObjects(By.desc(tout)).mapNotNull { runCatching { it.contentDescription }.getOrNull() }
        }.getOrDefault(emptyList()).distinct().joinToString(separator = " | ").take(EXTRAIT)
    }

    /** Cherche puis clique, et recommence si la cible a bougé. */
    private fun clique(libelle: String) {
        repeat(ESSAIS) {
            val cible = device.findObject(By.textContains(libelle)) ?: device.findObject(By.descContains(libelle))
            if (cible != null && runCatching { cible.click() }.isSuccess) return
            device.waitForIdle(PAS_MS)
        }
        fail("Jamais cliquable : $libelle" + System.lineSeparator() + "Il montrait : " + ceQuOnVoit())
    }

    private companion object {
        const val AGE = 30L
        const val TAILLE_CM = 175.0
        const val SEANCES = 2
        const val ATTENTE_MS = 20_000L
        const val PAS_MS = 500L

        /** Vingt essais d'une demi-seconde par recherche : vingt secondes en tout. */
        const val ESSAIS = 20

        /** Le temps qu'on laisse a une liste qui se complete avant d'y toucher. */
        const val REPOS_MS = 1_500L

        /** Six glissees : deux suffisent a un journal court, six a une journee chargee. */
        const val DEROULES = 6

        /** Un glissé lent : une chiquenaude lance la liste sous le clic. */
        const val GLISSE_PAS = 60

        const val KCAL = 2400.0
        const val PROTEINES = 120.0
        const val GLUCIDES = 280.0
        const val SUCRES = 60.0
        const val LIPIDES = 80.0
        const val FIBRES = 30.0

        /** Deux lettres, le seuil de la recherche ; « to » pour tomate et tomato. */
        const val LETTRES = "to"

        /** Ce qu'un champ de saisie Compose annonce a l'arbre d'accessibilite. */
        const val SAISIE = "android.widget.EditText"

        /** Ce qu'une ligne de resultat porte toujours, et qui ne se traduit pas. */
        const val ENERGIE = "kcal"

        /** Une énergie chiffrée : « kcal left » sous le compteur n'est pas un plat. */
        val LIGNE_AVEC_ENERGIE: Pattern = Pattern.compile(".*\\d+\\s*$ENERGIE.*")

        /** La fin de la description de l'anneau, celle qui ne porte aucun chiffre. */
        const val OUVRE_LA_PROGRESSION = "progress"

        /** De quoi reconnaitre l'ecran sans noyer le journal de test. */
        const val EXTRAIT = 700

        /** Les entrées du hub, sans Open Food Facts, en réserve. */
        val SECTIONS = listOf(
            SettingsStrings.string.settings_profile_title,
            SettingsStrings.string.settings_ai_title,
            SettingsStrings.string.settings_backup_title,
            SettingsStrings.string.settings_photos_title,
            SettingsStrings.string.settings_appearance_title,
            SettingsStrings.string.settings_notices_title,
        )
    }
}
