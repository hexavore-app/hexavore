package app.hexavore

import android.Manifest
import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import app.hexavore.domain.backup.Snapshot
import app.hexavore.domain.diary.Dish
import app.hexavore.feature.entry.EntryTestTags
import app.hexavore.feature.home.HomeTestTags
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.util.regex.Pattern
import kotlin.math.abs
import kotlin.math.roundToInt
import app.hexavore.feature.entry.R as EntryStrings
import app.hexavore.feature.home.R as HomeStrings
import app.hexavore.feature.search.R as SearchStrings
import app.hexavore.feature.settings.R as SettingsStrings

/**
 * Les trois parcours qui ne doivent jamais casser (docs/developpement.md) : corriger une
 * ligne, écrire sur un jour passé, et l'aller-retour de la sauvegarde. Chacun est jugé dans
 * la base, par le vrai graphe, et à l'écran par le chiffre des kcal restantes, trouvé par
 * son `testTag`. Aucun texte n'est vérifié ; les libellés servent seulement à trouver où
 * appuyer, par leurs ressources.
 */
@RunWith(AndroidJUnit4::class)
class ParcoursJourneyTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private val device: UiDevice get() = UiDevice.getInstance(instrumentation)
    private val ecran by lazy { Ecran(instrumentation) }

    private val graph: JourneyGraph
        get() = EntryPointAccessors.fromApplication(context.applicationContext, JourneyGraph::class.java)

    private val documents = mutableListOf<Instrumentation.ActivityMonitor>()

    /** La permission de notifier est accordée d'avance : sa boîte couvrirait l'accueil. */
    @Before
    fun laPermissionDeNotifierEstAccordee() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        runCatching {
            instrumentation.uiAutomation.grantRuntimePermission(
                context.packageName,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        }
    }

    /** L'objectif court depuis une semaine : hier a son chiffre, comme aujourd'hui. */
    @Before
    fun unProfilExiste() = graph.ecritUnProfilEtUnObjectif(joursAvant = 7)

    @After
    fun retireLesDocuments() = documents.forEach(instrumentation::removeMonitor)

    /** (3) Corriger une ligne : la base porte la nouvelle quantité, et le total suit. */
    @Test
    fun corriger_une_ligne_met_les_totaux_a_jour() {
        val aujourdHui = graph.clock().today()
        ouvreLAccueil()
        ajouteLePremierAliment()
        val avant = attendLesPlats(aujourdHui) { it.size == 1 }.single().entries.single()
        assertEquals(restantAttendu(aujourdHui), chiffreRestant())

        ouvreLePlat()
        // Le double, en entier : ni virgule ni point a faire comprendre au champ.
        val nouvelle = (avant.quantity * 2).roundToInt().coerceAtLeast(1)
        quantite().text = nouvelle.toString()
        ecran.fermeLeClavier()
        // La feuille de la ligne recouvre l'enregistrement : on la referme d'abord.
        ecran.clique(ecran.texte(EntryStrings.string.entry_line_close))
        ecran.clique(ecran.texte(EntryStrings.string.entry_save))
        ecran.attend(HomeStrings.string.home_more_ways)

        val apres = attendLesPlats(aujourdHui) { plats ->
            plats.singleOrNull()?.entries?.singleOrNull()?.quantity == nouvelle.toDouble()
        }.single().entries.single()
        val rapport = nouvelle / avant.quantity
        assertEquals("grammes", avant.grams * rapport, apres.grams, TOLERANCE)
        assertEquals("kcal", avant.macros.kcal * rapport, apres.macros.kcal, TOLERANCE * rapport)
        attendLeChiffreRestant(restantAttendu(aujourdHui))
    }

    /**
     * (4) Un jour passé, un ajout, puis le retour : le plat est écrit à sa date, aujourd'hui
     * reste vide, et l'écran revient sur aujourd'hui.
     */
    @Test
    fun ajouter_sur_un_jour_passe_puis_revenir_a_aujourd_hui() {
        val aujourdHui = graph.clock().today()
        val hier = aujourdHui.minusDays(1)
        ouvreLAccueil()

        glisseVersLaVeille()
        val retour = By.res(HomeTestTags.BACK_TO_TODAY)
        assertTrue("La puce de retour n'est pas venue.", device.wait(Until.hasObject(retour), ATTENTE_MS))
        ajouteLePremierAliment()

        attendLesPlats(hier) { it.size == 1 }
        assertTrue("Un plat ajoute hier est arrive aujourd'hui.", plats(aujourdHui).isEmpty())
        attendLeChiffreRestant(restantAttendu(hier))

        device.findObject(retour).click()
        assertTrue("La puce de retour est restee.", device.wait(Until.gone(retour), ATTENTE_MS))
        attendLeChiffreRestant(restantAttendu(aujourdHui))
    }

    /**
     * (5) Exporter, tout effacer, réimporter : l'instantané est le même qu'avant l'export,
     * à l'heure de l'export près.
     */
    @Test
    fun exporter_effacer_importer_rend_le_meme_etat() {
        val aujourdHui = graph.clock().today()
        ouvreLAccueil()
        ajouteLePremierAliment()
        attendLesPlats(aujourdHui) { it.size == 1 }
        val avant = runBlocking { graph.snapshots().capture() }

        val fichier = File(context.cacheDir, "parcours-sauvegarde.zip").apply { delete() }
        choisiraLeDocument(Intent.ACTION_CREATE_DOCUMENT, Uri.fromFile(fichier))
        choisiraLeDocument(Intent.ACTION_OPEN_DOCUMENT, Uri.fromFile(fichier))

        ouvreLaSauvegarde()
        ecran.clique(ecran.texte(SettingsStrings.string.backup_export_action))
        attendQue("le fichier exporte") { fichier.length() > 0 }

        ecran.clique(ecran.texte(SettingsStrings.string.backup_erase_action))
        ecran.attend(SettingsStrings.string.backup_erase_confirm_title)
        ecran.champsDeSaisie().single().text = ecran.texte(SettingsStrings.string.backup_erase_word)
        cliqueDansLaBoite(
            titre = SettingsStrings.string.backup_erase_confirm_title,
            bouton = SettingsStrings.string.backup_erase_confirm_accept,
        )
        attendQue("l'effacement") { runBlocking { graph.snapshots().capture().profile == null } }

        ecran.clique(ecran.texte(SettingsStrings.string.backup_import_action))
        ecran.attend(SettingsStrings.string.backup_restore_confirm_title)
        cliqueDansLaBoite(
            titre = SettingsStrings.string.backup_restore_confirm_title,
            bouton = SettingsStrings.string.backup_restore_confirm_accept,
        )
        attendQue("la restauration") { runBlocking { graph.snapshots().capture().profile != null } }

        val apres = runBlocking { graph.snapshots().capture() }
        assertEquals(avant.horsExport(), apres.horsExport())
    }

    // --- les gestes ----------------------------------------------------------------

    private fun ouvreLAccueil() {
        ActivityScenario.launch(MainActivity::class.java)
        ecran.attend(HomeStrings.string.home_more_ways)
        congedieLeTour()
        ecran.attend(HomeStrings.string.home_more_ways)
    }

    /** Passe le tour guidé s'il se présente : son voile avale les gestes. */
    private fun congedieLeTour() {
        val passer = By.textContains(ecran.texte(HomeStrings.string.tour_skip))
        if (device.wait(Until.hasObject(passer), Ecran.REPOS_MS) == true) {
            device.findObject(passer)?.click()
            ecran.seRepose()
        }
    }

    /**
     * Ajoute la première ligne de la recherche, sans nommer d'aliment, sur le jour
     * affiché.
     */
    private fun ajouteLePremierAliment() {
        ecran.clique(ecran.texte(HomeStrings.string.home_more_ways))
        ecran.attend(HomeStrings.string.home_add_by_hand)
        ecran.clique(ecran.texte(HomeStrings.string.home_add_by_hand))
        ecran.attend(SearchStrings.string.search_field_label)
        val champ = device.wait(Until.findObject(By.clazz(Ecran.SAISIE)), ATTENTE_MS)
        requireNotNull(champ) { "Le champ de recherche ne repond pas." }.text = LETTRES
        prendLaPremiereLigne()
        ecran.attend(EntryStrings.string.entry_save)
        ecran.fermeLeClavier()
        ecran.clique(ecran.texte(EntryStrings.string.entry_save))
        ecran.attend(HomeStrings.string.home_more_ways)
    }

    /** Ouvre la première ligne, jusqu'à ce qu'elle se laisse ouvrir : les résultats arrivent par vagues. */
    private fun prendLaPremiereLigne() {
        ecran.attendLeLibelle(ENERGIE)
        repeat(Ecran.ESSAIS) {
            val ligne = device.findObject(By.text(LIGNE_AVEC_ENERGIE))
            if (ligne != null && runCatching { ligne.click() }.isSuccess) return
            device.waitForIdle(Ecran.PAS_MS)
        }
        fail("Aucune ligne ne s'est laissee ouvrir. Il montrait : " + ecran.ceQuOnVoit())
    }

    /** Ouvre le seul plat du jour, sous le chiffre, par sa ligne d'énergie. */
    private fun ouvreLePlat() {
        repeat(Ecran.ESSAIS) {
            val plat = device.findObjects(By.text(LIGNE_AVEC_ENERGIE))
                .lastOrNull { it.visibleBounds.centerY() in device.displayHeight / 4..device.displayHeight * 7 / 8 }
            if (plat != null && runCatching { plat.click() }.isSuccess && ligneVisible()) return
            device.swipe(
                device.displayWidth / 2,
                device.displayHeight * 3 / 4,
                device.displayWidth / 2,
                device.displayHeight / 2,
                GLISSE_LENT,
            )
            device.waitForIdle(Ecran.PAS_MS)
        }
        fail("Le plat ne s'est pas ouvert. Il montrait : " + ecran.ceQuOnVoit())
    }

    private fun ligneVisible(): Boolean =
        device.wait(Until.hasObject(By.res(EntryTestTags.LINE)), ATTENTE_COURTE_MS) == true

    /** Le champ de quantité vit dans le tiroir de la ligne, replié au départ. */
    private fun quantite(): UiObject2 {
        // Un second appui sur la ligne fermerait le tiroir : on n'ouvre que s'il est fermé.
        if (!device.hasObject(By.res(EntryTestTags.QUANTITY))) {
            device.wait(Until.findObject(By.res(EntryTestTags.LINE)), ATTENTE_MS)?.click()
        }
        return requireNotNull(device.wait(Until.findObject(By.res(EntryTestTags.QUANTITY)), ATTENTE_MS)) {
            "Pas de champ de quantite. Il montrait : " + ecran.ceQuOnVoit()
        }
    }

    /** Vers la droite, sous le calendrier et à côté de l'hexagone, qui prend le geste. */
    private fun glisseVersLaVeille() {
        val y = device.displayHeight * 2 / 3
        device.swipe(device.displayWidth / 10, y, device.displayWidth * 9 / 10, y, GLISSE_VIF)
        ecran.seRepose()
    }

    private fun ouvreLaSauvegarde() {
        ecran.clique(ecran.texte(HomeStrings.string.home_open_profile))
        ecran.attend(SettingsStrings.string.settings_title)
        ecran.clique(ecran.texte(SettingsStrings.string.settings_backup_title))
        ecran.attend(SettingsStrings.string.backup_export_action)
    }

    /**
     * Le sélecteur de documents ne s'ouvre pas : l'application reçoit [uri] comme si on
     * l'avait choisi. `file://`, que `ContentResolver` lit et écrit comme un document.
     */
    private fun choisiraLeDocument(action: String, uri: Uri) {
        val reponse = Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(uri))
        val moniteur = object : Instrumentation.ActivityMonitor() {
            override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? = reponse.takeIf {
                intent.action ==
                    action
            }
        }
        instrumentation.addMonitor(moniteur)
        documents += moniteur
    }

    /**
     * Clique un bouton de la boîte qui porte ce titre : la carte derrière elle a parfois le
     * même libellé.
     */
    private fun cliqueDansLaBoite(titre: Int, bouton: Int) {
        repeat(Ecran.ESSAIS) {
            var racine = device.findObject(By.text(ecran.texte(titre)))
            while (racine?.parent != null) racine = racine.parent
            val cible = racine?.findObject(By.text(ecran.texte(bouton)))
            if (cible != null && runCatching { cible.click() }.isSuccess) return
            device.waitForIdle(Ecran.PAS_MS)
        }
        fail("Pas de bouton dans la boite. Il montrait : " + ecran.ceQuOnVoit())
    }

    // --- ce qu'on lit ----------------------------------------------------------------

    private fun plats(jour: LocalDate): List<Dish> = runBlocking { graph.diary().observeDay(jour).first() }

    private fun attendLesPlats(jour: LocalDate, condition: (List<Dish>) -> Boolean): List<Dish> {
        attendQue("les plats du $jour") { condition(plats(jour)) }
        return plats(jour)
    }

    /** Ce que l'accueil doit montrer ce jour-là : l'objectif moins ce qui est noté. */
    private fun restantAttendu(jour: LocalDate): Int {
        val objectif = runBlocking { requireNotNull(graph.goals().observeCurrent().first()) }.daily.kcal
        val mange = plats(jour).sumOf { plat -> plat.entries.sumOf { it.macros.kcal } }
        return abs(objectif - mange).roundToInt()
    }

    private fun chiffreRestant(): Int? = runCatching {
        device.wait(Until.findObject(By.res(HomeTestTags.REMAINING)), ATTENTE_MS)?.text?.toInt()
    }.getOrNull()

    private fun attendLeChiffreRestant(attendu: Int) {
        var vu: Int? = null
        repeat(Ecran.ESSAIS) {
            vu = chiffreRestant()
            if (vu == attendu) return
            device.waitForIdle(Ecran.PAS_MS)
        }
        fail("L'accueil montre $vu kcal restantes, la base en dit $attendu.")
    }

    private fun attendQue(quoi: String, condition: () -> Boolean) {
        repeat(Ecran.ESSAIS) {
            if (condition()) return
            device.waitForIdle(Ecran.PAS_MS)
            Thread.sleep(Ecran.PAS_MS)
        }
        fail("Jamais arrive : $quoi. Il montrait : " + ecran.ceQuOnVoit())
    }

    /** L'heure de l'export change forcément ; tout le reste doit revenir. */
    private fun Snapshot.horsExport() = copy(exportedAt = Instant.EPOCH)

    private companion object {
        const val ATTENTE_MS = 20_000L
        const val ATTENTE_COURTE_MS = 3_000L

        /** Un glissé lent : une chiquenaude lance la liste sous le clic. */
        const val GLISSE_LENT = 60

        /** Un glissé franc : la journée suit au-delà du quart de l'écran. */
        const val GLISSE_VIF = 20

        /** Deux lettres, le seuil de la recherche ; « to » pour tomate et tomato. */
        const val LETTRES = "to"

        /** Ce qu'une ligne de résultat ou un plat porte toujours, et qui ne se traduit pas. */
        const val ENERGIE = "kcal"

        val LIGNE_AVEC_ENERGIE: Pattern = Pattern.compile(".*\\d+\\s*$ENERGIE.*")

        /** Un dixième de gramme ou de kcal : les arrondis du formulaire. */
        const val TOLERANCE = 0.1
    }
}
