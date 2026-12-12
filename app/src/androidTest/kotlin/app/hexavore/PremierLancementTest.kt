package app.hexavore

import android.Manifest
import android.os.Build
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern
import app.hexavore.core.designsystem.R as DesignStrings
import app.hexavore.feature.home.R as HomeStrings
import app.hexavore.feature.onboarding.R as OnboardingStrings

/**
 * Un premier lancement de bout en bout : les cinq questions, le tour guidé, l'accueil, un
 * repas noté. C'est la jonction qui a cassé (le tour bloquait sur un Galaxy S24). Fragile
 * par nature : chaque étape échoue en nommant ce que l'écran portait. Exige une
 * installation neuve (`clearPackageData`).
 */
@RunWith(AndroidJUnit4::class)
class PremierLancementTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val ecran by lazy { Ecran(instrumentation) }

    /**
     * La permission de notifier est accordée d'avance : une boîte du système a ses libellés
     * à elle, par langue et par version.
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

    /**
     * Le parcours complet en une méthode : six méthodes referaient chacune les cinq
     * questions.
     */
    @Test
    fun une_installation_neuve_va_de_l_avertissement_a_un_repas_note() {
        ActivityScenario.launch(MainActivity::class.java)

        accepteLAvertissement()
        ditQuiOnEst()
        ditCommentOnBouge()
        ditCeQuOnVeut()
        regardeSesCibles()

        traverseLeTour()
        noteUnRepasALaMain()
    }

    /** **1.** Le nom, la figure, et la case qui débloque « Continuer ». */
    private fun accepteLAvertissement() {
        ecran.attend(OnboardingStrings.string.onboarding_welcome_title)
        ecran.attend(DesignStrings.string.ds_medical_disclaimer)

        // La case d'abord : le bouton reste inerte tant qu'elle n'est pas cochee.
        ecran.clique(ecran.texte(DesignStrings.string.ds_medical_disclaimer))
        ecran.clique(ecran.texte(OnboardingStrings.string.onboarding_next))
    }

    /** **2.** Date de naissance, sexe, taille, poids. */
    private fun ditQuiOnEst() {
        ecran.attend(OnboardingStrings.string.onboarding_you_title)
        // La phrase de confidentialite, a l'endroit ou l'on commence a saisir.
        ecran.attend(OnboardingStrings.string.onboarding_privacy)

        choisitUneDateDeNaissance()
        ecran.clique(ecran.texte(OnboardingStrings.string.onboarding_sex_unspecified))
        remplitTailleEtPoids()

        ecran.fermeLeClavier()
        ecran.clique(ecran.texte(OnboardingStrings.string.onboarding_next))
    }

    /** **3.** Le métier, puis le nombre de séances. */
    private fun ditCommentOnBouge() {
        ecran.attend(OnboardingStrings.string.onboarding_work_title)
        ecran.clique(ecran.texte(OnboardingStrings.string.onboarding_work_desk))

        ecran.attend(OnboardingStrings.string.onboarding_sessions_title)
        // Deux seances, un nombre sans libelle traduit.
        ecran.clique(SEANCES)

        ecran.clique(ecran.texte(OnboardingStrings.string.onboarding_next))
    }

    /** L'objectif « Maintenir » : ni poids cible ni échéance. */
    private fun ditCeQuOnVeut() {
        ecran.attend(OnboardingStrings.string.onboarding_objective_title)
        ecran.clique(ecran.texte(OnboardingStrings.string.onboarding_strategy_maintain))
        ecran.clique(ecran.texte(OnboardingStrings.string.onboarding_next))
    }

    /** **5.** Les six chiffres, puis « C'est parti ». */
    private fun regardeSesCibles() {
        ecran.attend(OnboardingStrings.string.onboarding_result_title)
        ecran.clique(ecran.texte(OnboardingStrings.string.onboarding_start))
    }

    /**
     * Le tour, passé au doigt par « Passer » : la sortie doit rendre l'accueil utilisable.
     * Ses bulles sont parcourues par [TourJourneyTest].
     */
    private fun traverseLeTour() {
        ecran.attend(HomeStrings.string.home_more_ways)
        // La bulle de la cle ouvre le tour, et se remet a plus tard.
        ecran.attend(HomeStrings.string.tour_ai_title)
        ecran.seRepose()
        ecran.appuieCommeUnDoigt(ecran.texte(HomeStrings.string.tour_later))
        ecran.attend(HomeStrings.string.tour_day_title)
        ecran.seRepose()

        ecran.appuieCommeUnDoigt(ecran.texte(HomeStrings.string.tour_skip))

        ecran.attendLaDisparition(HomeStrings.string.tour_day_title)
        ecran.attendLaDisparition(HomeStrings.string.tour_skip)
    }

    /** Un repas noté par le catalogue : sans clé, l'IA est verrouillée. */
    private fun noteUnRepasALaMain() {
        ecran.clique(ecran.texte(HomeStrings.string.home_more_ways))
        ecran.attend(HomeStrings.string.home_add_by_hand)
        ecran.clique(ecran.texte(HomeStrings.string.home_add_by_hand))

        val champs = ecran.champsDeSaisie()
        assertTrue(
            "La recherche n'offre pas de champ de saisie." + System.lineSeparator() +
                "Elle montrait : " + ecran.ceQuOnVoit(),
            champs.isNotEmpty(),
        )
        champs.first().text = LETTRES

        // `kcal` s'ecrit pareil dans les deux langues.
        ecran.attendLeLibelle(ENERGIE)
    }

    /**
     * Une date de naissance, par la grille des années (l'en-tête porte quatre chiffres dans
     * toutes les langues), puis le 15.
     */
    private fun choisitUneDateDeNaissance() {
        ecran.clique(ecran.texte(OnboardingStrings.string.onboarding_birth_date))
        ecran.attend(DesignStrings.string.ds_date_confirm)

        basculeSurLaGrilleDesAnnees()

        val annee = anneeDeNaissance()
        ecran.clique(annee)
        ecran.clique(JOUR)
        ecran.clique(ecran.texte(DesignStrings.string.ds_date_confirm))

        // Sans date, Continuer reste inerte.
        ecran.attendLaDisparitionDuLibelle(ecran.texte(DesignStrings.string.ds_date_confirm))
    }

    /** Ouvre la grille par l'en-tête à quatre chiffres. */
    private fun basculeSurLaGrilleDesAnnees() {
        val entete = ecran.ceQuOnVoit().let { ANNEE.matcher(it) }
        if (!entete.find()) {
            fail(
                "Le selecteur de date n'affiche aucune annee a quatre chiffres : " +
                    "l'en-tete a change de forme." + System.lineSeparator() +
                    "Il montrait : " + ecran.ceQuOnVoit(),
            )
        }
        ecran.clique(entete.group())
    }

    /**
     * L'année qui suit celle de l'en-tête : visible sans défiler, et distincte de
     * l'en-tête.
     */
    private fun anneeDeNaissance(): String {
        val ouverture = ANNEE.matcher(ecran.ceQuOnVoit())
        if (!ouverture.find()) {
            fail("La grille des annees ne montre aucune annee." + System.lineSeparator() + ecran.ceQuOnVoit())
        }
        return (ouverture.group().toInt() + 1).toString()
    }

    /** La taille puis le poids, les deux derniers des trois champs attendus. */
    private fun remplitTailleEtPoids() {
        val champs = ecran.champsDeSaisie()
        if (champs.size < CHAMPS_ATTENDUS) {
            fail(
                "  Qui vous etes  montre ${champs.size} champs de saisie au lieu de " +
                    "$CHAMPS_ATTENDUS : la question a change de forme." + System.lineSeparator() +
                    "Elle montrait : " + ecran.ceQuOnVoit(),
            )
        }
        champs[champs.size - 2].text = TAILLE_CM
        champs[champs.size - 1].text = POIDS_KG
    }

    private companion object {
        /** Date, taille, poids : la date ne s'ecrit pas, mais elle compte dans l'arbre. */
        const val CHAMPS_ATTENDUS = 3

        const val TAILLE_CM = "175"
        const val POIDS_KG = "70"
        const val JOUR = "15"
        const val SEANCES = "2"

        /** Deux lettres : la recherche n'ouvre pas en dessous, et elle le dit elle-meme. */
        const val LETTRES = "to"

        /** Ce qu'une ligne de resultat porte toujours, et qui ne se traduit pas. */
        const val ENERGIE = "kcal"

        /** Une annee sur quatre chiffres, qui commence par 1 ou 2. */
        val ANNEE: Pattern = Pattern.compile("""\b[12]\d{3}\b""")
    }
}
