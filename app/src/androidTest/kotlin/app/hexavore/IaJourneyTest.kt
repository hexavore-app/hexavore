package app.hexavore

import android.Manifest
import android.os.Build
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.hexavore.domain.ai.AiProvider
import app.hexavore.domain.ai.ApiKey
import app.hexavore.domain.ai.ProviderCredentials
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.EntrySource
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import app.hexavore.feature.entry.R as EntryStrings
import app.hexavore.feature.home.R as HomeStrings
import app.hexavore.feature.settings.R as SettingsStrings

/**
 * L'IA, **pour de vrai** : une vraie clé Gemini, de vrais appels, le vrai graphe.
 *
 * ### Ce que les autres tests ne peuvent pas dire
 *
 * Les adaptateurs d'IA sont éprouvés contre un serveur local, qui répond ce qu'on lui a
 * appris. Il ne dit pas si le modèle suggéré existe encore, si Google a changé la forme
 * d'une réponse, ni si l'analyse approfondie sait toujours interroger le catalogue.
 * Seul un appel réel le dit — et c'est l'utilisateur qui le découvrirait sinon.
 *
 * ### Ce qu'ils jugent
 *
 * **Que le chemin aboutit**, pas ce que le modèle répond : deux analyses de la même
 * phrase ne rendent pas les mêmes lignes, et un test qui citerait un aliment casserait
 * au premier changement de modèle. La preuve est dans le journal — un plat écrit, venu
 * de l'IA, avec des lignes et de l'énergie.
 *
 * ### Comment les lancer
 *
 * La clé se pose dans `.env` à la racine (voir `.env.example`), puis :
 * `./gradlew :app:api36DebugAndroidTest -Pia`. Sans `-Pia`, ils ne tournent pas.
 */
@IaReelle
@RunWith(AndroidJUnit4::class)
class IaJourneyTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val ecran by lazy { Ecran(instrumentation) }

    private val graph: JourneyGraph
        get() = EntryPointAccessors.fromApplication(
            instrumentation.targetContext.applicationContext,
            JourneyGraph::class.java,
        )

    /**
     * Un profil, et le tour déjà vu : ces tests regardent l'IA, pas le premier lancement,
     * qui a les siens. Le voile du tour avalerait sinon le premier geste.
     */
    @Before
    fun unProfilExiste() {
        graph.ecritUnProfilEtUnObjectif()
        runBlocking { graph.tour().markSeen() }
    }

    /**
     * La permission de notifier, accordée d'avance comme dans [PremierLancementTest] :
     * sans onboarding, l'accueil la demande, et la boîte du système couvre l'écran.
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

    /** La clé de `.env` est acceptée par Gemini, **par l'écran des clés**, comme un utilisateur la poserait. */
    @Test
    fun la_cle_est_acceptee_depuis_les_reglages() {
        val cle = cleGemini()
        ouvreLAccueil()
        ecran.clique(ecran.texte(HomeStrings.string.home_open_profile))
        ecran.clique(ecran.texte(SettingsStrings.string.settings_ai_title))
        ecran.clique(AiProvider.GEMINI.displayName)

        val champs = ecran.champsDeSaisie()
        assertTrue("Le champ de la clé n'est pas venu. Il montrait : " + ecran.ceQuOnVoit(), champs.isNotEmpty())
        champs.first().text = cle
        ecran.fermeLeClavier()
        ecran.clique(ecran.texte(SettingsStrings.string.ai_validate))

        // La validation est un appel reel : on attend que la cle soit **rangee**, et non
        // seulement que l'ecran change -- un refus le laisse en place, avec sa raison.
        attendQue("Gemini n'a pas accepté la clé.") {
            runBlocking { graph.aiCredentials().observe().first().active } == AiProvider.GEMINI
        }
    }

    /** Une phrase, analysée par Gemini, devient un plat **écrit** dans le journal. */
    @Test
    fun une_phrase_devient_un_repas_note() {
        poseLaCle(cleGemini())
        ouvreLAccueil()
        val avant = platsDuJour()

        decritUnRepas()
        attendLaValidationOuLEchec()
        ecran.clique(ecran.texte(EntryStrings.string.entry_save))
        ecran.attend(HomeStrings.string.home_more_ways)

        val nouveaux = runBlocking { graph.diary().observeDay(graph.clock().today()).first() }
            .filter { it.id !in avant }
        assertEquals("Un seul plat aurait dû être écrit : $nouveaux", 1, nouveaux.size)
        val plat = nouveaux.single()
        assertEquals(EntrySource.TEXT_AI, plat.source)
        assertTrue("Le plat n'a aucune ligne.", plat.entries.isNotEmpty())
        assertTrue("Le plat n'a aucune énergie.", plat.entries.sumOf { it.macros.kcal } > 0.0)
    }

    /**
     * Une clé fausse est **refusée**, et l'accueil propose la saisie à la main.
     *
     * Le refus vient de Google, pas d'un serveur local : c'est la forme réelle de sa
     * réponse qui est lue ici. Ce test ne consomme aucun quota.
     */
    @Test
    fun une_cle_fausse_laisse_la_saisie_a_la_main() {
        poseLaCle(CLE_FAUSSE)
        ouvreLAccueil()
        val avant = platsDuJour()

        decritUnRepas()
        attendQue("L'échec n'a pas été montré.") { ecran.estLa(ecran.texte(HomeStrings.string.home_analyse_manual)) }

        assertEquals(avant, platsDuJour())
    }

    // --- les gestes ------------------------------------------------------------------

    private fun ouvreLAccueil() {
        ActivityScenario.launch(MainActivity::class.java)
        ecran.attend(HomeStrings.string.home_more_ways)
    }

    /**
     * Le champ de l'accueil, trouvé par sa classe : c'est le seul champ de saisie de
     * l'écran, et son libellé n'est qu'une étiquette où écrire n'écrit nulle part.
     */
    private fun decritUnRepas() {
        attendQue("Le champ de description n'est pas venu.") { ecran.champsDeSaisie().isNotEmpty() }
        // **Toucher, puis ecrire**, comme un doigt. Ecrit sans focus, le texte paraissait
        // un instant puis s'effacait : le bouton d'envoi ne venait jamais.
        ecran.champsDeSaisie().first().click()
        attendQue("Le champ de description n'a pas pris le focus.") { ecran.champsDeSaisie().first().isFocused }
        ecran.champsDeSaisie().first().text = REPAS
        ecran.clique(ecran.texte(HomeStrings.string.home_send_description))
    }

    /** La validation, ou l'échec de l'analyse — qui s'arrête alors **en disant pourquoi**. */
    private fun attendLaValidationOuLEchec() {
        val validation = ecran.texte(EntryStrings.string.entry_save)
        val echec = ecran.texte(HomeStrings.string.home_analyse_manual)
        attendQue("L'analyse n'a rien proposé.") {
            if (ecran.estLa(echec)) fail("L'analyse a échoué. L'écran montrait : " + ecran.ceQuOnVoit())
            ecran.estLa(validation)
        }
    }

    private fun poseLaCle(cle: String) = runBlocking {
        graph.aiCredentials().save(
            AiProvider.GEMINI,
            ProviderCredentials(
                apiKey = ApiKey(cle),
                model = AiProvider.GEMINI.suggestedModels.first(),
                baseUrl = AiProvider.GEMINI.defaultBaseUrl,
            ),
        )
    }

    private fun platsDuJour(): Set<DishId> =
        runBlocking { graph.diary().observeDay(graph.clock().today()).first() }.map { it.id }.toSet()

    /**
     * Attend une condition, **le temps d'un appel réel**.
     *
     * Plus long que les vingt secondes d'[Ecran] : une analyse approfondie fait plusieurs
     * allers-retours avec le modèle, et le palier gratuit fait parfois patienter.
     */
    private fun attendQue(raison: String, condition: () -> Boolean) {
        repeat(ESSAIS_IA) {
            if (condition()) return
            SystemClock.sleep(PAS_MS)
        }
        fail(raison + System.lineSeparator() + "Il montrait : " + ecran.ceQuOnVoit())
    }

    /**
     * La clé que Gradle a lue dans `.env`.
     *
     * **Absente, le test échoue au lieu de s'écarter** : on ne le lance qu'avec `-Pia`,
     * donc en voulant l'appel réel. Un vert obtenu sans appeler personne mentirait.
     */
    private fun cleGemini(): String =
        InstrumentationRegistry.getArguments().getString(ARGUMENT_CLE)?.takeIf { it.isNotBlank() }
            ?: throw AssertionError("Aucune clé Gemini : ajoute GEMINI_API_KEY=... dans .env, à la racine du dépôt.")

    private companion object {
        const val ARGUMENT_CLE = "geminiApiKey"

        /** Cent vingt essais d'une demi-seconde : une minute par attente. */
        const val ESSAIS_IA = 120
        const val PAS_MS = 500L

        /** Une phrase banale : ce test ne juge pas ce que le modèle en tire. */
        const val REPAS = "un bol de riz et deux oeufs durs"

        /** La forme d'une clé Google, et aucune clé réelle derrière. */
        const val CLE_FAUSSE = "AIzaSyHexavoreCleFausseDeTest00000000000"
    }
}
