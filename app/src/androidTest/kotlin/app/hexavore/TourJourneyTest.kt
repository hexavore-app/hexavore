package app.hexavore

import android.Manifest
import android.os.Build
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import app.hexavore.feature.home.R as HomeStrings

/**
 * Le tour guidé joué jusqu'au bout : il s'en va quand on le demande (au clic et au doigt),
 * il se traverse en entier, il ne revient pas, et son voile retient ce qui est dessous. Né
 * d'un tour impossible à quitter sur un Galaxy S24. Chaque méthode exige une installation
 * neuve (`clearPackageData`) ; profil et objectif sont écrits par le graphe.
 */
@RunWith(AndroidJUnit4::class)
class TourJourneyTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val ecran by lazy { Ecran(instrumentation) }

    private val graph: JourneyGraph
        get() = EntryPointAccessors.fromApplication(
            instrumentation.targetContext.applicationContext,
            JourneyGraph::class.java,
        )

    /**
     * La permission de notifier est accordée d'avance : sa boîte se poserait sur le tour.
     * La collision est éprouvée par [PremierLancementTest].
     */
    @Before
    fun laPermissionDeNotifierEstAccordee() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        runCatching {
            instrumentation.uiAutomation.grantRuntimePermission(
                instrumentation.targetContext.packageName,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        }
    }

    @Before
    fun unProfilExisteEtLeTourNaPasEteVu() = runBlocking {
        val aujourdHui = graph.clock().today()
        graph.profiles().save(
            UserProfile(
                birthDate = aujourdHui.minusYears(AGE),
                sex = Sex.UNSPECIFIED,
                heightCm = TAILLE_CM,
                activity = Activity(WorkActivity.DESK, WeeklySessions(SEANCES)),
            ),
        )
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

        // L'installation est neuve, sinon aucun tour ne se montre et tout passe au vert.
        val dejaVu = graph.tour().observeSeen().first()
        assertFalse(
            "Le tour a deja ete vu sur cette installation : ces tests demandent " +
                "clearPackageData (orchestrateur). Voir le KDoc de la classe.",
            dejaVu,
        )
    }

    /** Le point de départ de tout le reste : sur une installation neuve, le tour arrive. */
    @Test
    fun le_tour_se_montre_au_premier_lancement() {
        ouvreLAccueil()
        ecran.attend(HomeStrings.string.tour_configure)
        ecran.attend(HomeStrings.string.tour_later)

        passeLaCle()
        ecran.attend(HomeStrings.string.tour_skip)
        ecran.attend(HomeStrings.string.tour_next)
    }

    /**
     * « Passer » au clic immobile : le témoin de
     * [passer_congedie_le_tour_quand_le_doigt_bouge]. Les deux encadrent le défaut.
     */
    @Test
    fun passer_congedie_le_tour() {
        ouvreLAccueil()
        passeLaCle()

        ecran.clique(ecran.texte(HomeStrings.string.tour_skip))

        ecran.attendLaDisparition(HomeStrings.string.tour_day_title)
        ecran.attendLaDisparition(HomeStrings.string.tour_skip)
    }

    /** « Passer » quand le doigt tremble d'un pixel, comme sur un vrai téléphone. */
    @Test
    fun passer_congedie_le_tour_quand_le_doigt_bouge() {
        ouvreLAccueil()
        passeLaCle()

        ecran.appuieCommeUnDoigt(ecran.texte(HomeStrings.string.tour_skip))

        ecran.attendLaDisparition(HomeStrings.string.tour_day_title)
        ecran.attendLaDisparition(HomeStrings.string.tour_skip)
    }

    /**
     * Le retour du système congédie le tour et pose le souvenir. Il arrive par l'activité,
     * hors du voile.
     */
    @Test
    fun le_retour_arriere_congedie_le_tour() = runBlocking {
        ouvreLAccueil()
        passeLaCle()

        ecran.revientEnArriere()

        ecran.attendLaDisparition(HomeStrings.string.tour_day_title)
        ecran.attendLaDisparition(HomeStrings.string.tour_skip)
        assertTrue(
            "Le tour est parti au retour arriere, mais le souvenir n'a pas ete ecrit : " +
                "il reviendra au prochain lancement.",
            graph.tour().observeSeen().first(),
        )
    }

    /** **« Suivant » avance.** La première bulle s'en va, la deuxième arrive. */
    @Test
    fun suivant_fait_avancer_le_tour() {
        ouvreLAccueil()
        passeLaCle()

        ecran.appuieCommeUnDoigt(ecran.texte(HomeStrings.string.tour_next))

        ecran.attend(HomeStrings.string.tour_calories_title)
        ecran.attendLaDisparition(HomeStrings.string.tour_day_title)
    }

    /**
     * Le tour entier, bulle après bulle : la bulle annoncée s'affiche, et son bouton est
     * entièrement à l'écran. Sans clé, la première étape, celle de la clé, propose « Plus tard ».
     */
    @Test
    fun le_tour_se_raconte_en_entier_puis_s_en_va() {
        ouvreLAccueil()

        ETAPES.forEach { titre ->
            ecran.attend(titre)
            // Le bouton qui fait avancer, et la preuve qu'on peut l'atteindre.
            val suite = ecran.texte(if (titre == HomeStrings.string.tour_ai_title) LATER else NEXT)
            exigeUnBoutonEntierementVisible(suite, ecran.texte(titre))
            ecran.appuieCommeUnDoigt(suite)
        }

        // La derniere : sans cle, c'est l'etape degradee, et elle n'offre que  J'ai compris .
        ecran.attend(HomeStrings.string.tour_degraded_title)
        val fin = ecran.texte(HomeStrings.string.tour_done)
        exigeUnBoutonEntierementVisible(fin, ecran.texte(HomeStrings.string.tour_degraded_title))
        ecran.appuieCommeUnDoigt(fin)

        ecran.attendLaDisparition(HomeStrings.string.tour_degraded_title)
        // Et l'accueil repond de nouveau : le voile est bien parti, pas seulement la bulle.
        ecran.clique(ecran.texte(HomeStrings.string.home_more_ways))
        ecran.attend(HomeStrings.string.home_add_by_hand)
    }

    /**
     * Répondu une fois, jamais revu : on vérifie le souvenir écrit, car [TourViewModel] se
     * souvient dans le processus.
     */
    @Test
    fun le_tour_ne_revient_pas_apres_avoir_ete_passe() = runBlocking {
        ouvreLAccueil()
        passeLaCle()

        ecran.appuieCommeUnDoigt(ecran.texte(HomeStrings.string.tour_skip))
        ecran.attendLaDisparition(HomeStrings.string.tour_day_title)

        assertTrue(
            "Le tour est parti de l'ecran mais le souvenir n'a pas ete ecrit : il " +
                "reviendra au prochain lancement.",
            graph.tour().observeSeen().first(),
        )
    }

    /** Le voile retient ce qui est dessous : seuls les boutons de la bulle répondent. */
    @Test
    fun le_voile_retient_ce_qui_est_dessous() {
        ouvreLAccueil()
        passeLaCle()

        // Le + est dans l'arbre d'accessibilite, voile ou pas.
        ecran.appuieCommeUnDoigt(ecran.texte(HomeStrings.string.home_more_ways))
        ecran.seRepose()

        assertFalse(
            "La feuille d'ajout s'est ouverte pendant le tour : le voile ne retient plus rien." +
                System.lineSeparator() + "Il montrait : " + ecran.ceQuOnVoit(),
            ecran.estLa(ecran.texte(HomeStrings.string.home_add_by_hand)),
        )
        // Et la bulle, elle, est toujours la : rien n'a ete congedie par ce geste.
        assertTrue(ecran.estLa(ecran.texte(HomeStrings.string.tour_day_title)))
    }

    /**
     * Ouvre l'accueil et attend la première bulle du tour, qui arrive après l'écran : celle de
     * la clé, sans clé posée.
     */
    private fun ouvreLAccueil() {
        ActivityScenario.launch(MainActivity::class.java)
        ecran.attend(HomeStrings.string.home_more_ways)
        ecran.attend(HomeStrings.string.tour_ai_title)
        ecran.seRepose()
    }

    /** « Plus tard » sur la bulle de la clé : la visite passe à la journée. */
    private fun passeLaCle() {
        ecran.appuieCommeUnDoigt(ecran.texte(LATER))
        ecran.attend(HomeStrings.string.tour_day_title)
        ecran.seRepose()
    }

    /** Le bouton est-il entièrement visible (`visibleBounds`) ? */
    private fun exigeUnBoutonEntierementVisible(bouton: String, etape: String) {
        // On attend le bouton : la bulle se place en deux temps.
        ecran.attendLeLibelle(bouton)

        val cadre = ecran.cadre(bouton)
        assertTrue(
            "L'etape  $etape  ne montre pas  $bouton  dans l'ecran." +
                System.lineSeparator() + "Il montrait : " + ecran.ceQuOnVoit(),
            cadre != null,
        )
        requireNotNull(cadre)
        assertTrue(
            "L'etape  $etape  pose  $bouton  hors de l'ecran : $cadre pour une hauteur de " +
                "${ecran.hauteurEcran}.",
            cadre.height() > 0 && cadre.top >= 0 && cadre.bottom <= ecran.hauteurEcran,
        )
        assertTrue(
            "L'etape  $etape  pose  $bouton  hors de l'ecran en largeur : $cadre pour " +
                "${ecran.largeurEcran}.",
            cadre.width() > 0 && cadre.left >= 0 && cadre.right <= ecran.largeurEcran,
        )
    }

    private companion object {
        const val AGE = 30L
        const val TAILLE_CM = 175.0
        const val SEANCES = 2

        const val KCAL = 2400.0
        const val PROTEINES = 120.0
        const val GLUCIDES = 280.0
        const val SUCRES = 60.0
        const val LIPIDES = 80.0
        const val FIBRES = 30.0

        val NEXT = HomeStrings.string.tour_next
        val LATER = HomeStrings.string.tour_later

        /**
         * Les étapes à bouton, écrites et non lues de `TourStep` : une étape ajoutée fait
         * échouer le test.
         */
        val ETAPES = listOf(
            HomeStrings.string.tour_ai_title,
            HomeStrings.string.tour_day_title,
            HomeStrings.string.tour_calories_title,
            HomeStrings.string.tour_protein_title,
            HomeStrings.string.tour_fiber_title,
            HomeStrings.string.tour_carbs_title,
            HomeStrings.string.tour_sugars_title,
            HomeStrings.string.tour_fat_title,
            HomeStrings.string.tour_calendar_title,
            HomeStrings.string.tour_describe_title,
            HomeStrings.string.tour_photo_title,
            HomeStrings.string.tour_more_title,
            HomeStrings.string.tour_settings_title,
        )
    }
}
