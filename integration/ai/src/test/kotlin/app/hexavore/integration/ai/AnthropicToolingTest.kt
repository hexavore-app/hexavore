package app.hexavore.integration.ai

import app.hexavore.core.testing.TestDispatchers
import app.hexavore.domain.ai.AiConfiguration
import app.hexavore.domain.ai.AiError
import app.hexavore.domain.ai.AiProvider
import app.hexavore.domain.ai.ApiKey
import app.hexavore.domain.ai.CatalogueTool
import app.hexavore.domain.ai.FoodCandidate
import app.hexavore.domain.ai.LabelCandidates
import app.hexavore.domain.ai.RecognitionInput
import app.hexavore.domain.ai.RecognitionOutcome
import app.hexavore.domain.ai.TokenUsage
import app.hexavore.domain.food.Food
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.food.FoodSource
import app.hexavore.domain.nutrition.NutrientValues
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/**
 * La boucle d'outillage contre un serveur qui récite : les tours, ce que l'outil reçoit, ce
 * que la boucle fait de la réponse. Une référence inventée ne rejoint aucune fiche.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AnthropicToolingTest {
    private val server = MockWebServer()
    private val demandes = mutableListOf<List<String>>()

    @BeforeEach
    fun ouvrir() = server.start()

    @AfterEach
    fun fermer() = server.shutdown()

    @Test
    fun `le modele cherche, puis rend le repas`() = runTest {
        server.enqueue(appelDeRecherche("abricot"))
        server.enqueue(reponseFinale("abricot" to "13039"))

        val outcome = analyser()

        assertEquals(listOf(listOf("abricot")), demandes)
        val item = (outcome as RecognitionOutcome.Recognized).recognition.items.single()
        assertEquals(ABRICOT.id, item.chosen?.id)
    }

    @Test
    fun `une reference inventee ne rejoint aucune fiche`() = runTest {
        // Une reference inventee repart vers l'estimation.
        server.enqueue(appelDeRecherche("abricot"))
        server.enqueue(reponseFinale("abricot" to "99999"))

        val item = analyser().recognized().items.single()

        assertNull(item.chosen)
    }

    @Test
    fun `une reference absente laisse la ligne a l estimation`() = runTest {
        server.enqueue(appelDeRecherche("abricot"))
        server.enqueue(reponseFinale("abricot" to null))

        assertNull(analyser().recognized().items.single().chosen)
    }

    @Test
    fun `le modele peut rendre le repas sans chercher`() = runTest {
        // Le modele peut conclure sans chercher.
        server.enqueue(reponseFinale("abricot" to null))

        assertTrue(analyser() is RecognitionOutcome.Recognized)
        assertEquals(emptyList<List<String>>(), demandes)
    }

    @Test
    fun `les candidats partent avec leurs valeurs pour cent grammes`() = runTest {
        // Les teneurs partent avec les candidats.
        server.enqueue(appelDeRecherche("abricot"))
        server.enqueue(reponseFinale("abricot" to "13039"))

        analyser()

        server.takeRequest()
        val second = server.takeRequest().body.readUtf8()
        assertTrue(second.contains("pour_100g"), second.take(400))
        assertTrue(second.contains("13039"), second.take(400))
    }

    @Test
    fun `chaque reference rejoint sa propre ligne`() = runTest {
        // Plusieurs aliments, relies par libelle.
        server.enqueue(appelDeRecherche("abricot", "amande"))
        server.enqueue(reponseFinale("abricot" to "13039", "amande" to "15004"))

        val items = analyser().recognized().items

        assertEquals(ABRICOT.id, items.first { it.label == "abricot" }.chosen?.id)
        assertEquals(AMANDE.id, items.first { it.label == "amande" }.chosen?.id)
    }

    @Test
    fun `aucun schema de sortie ne part`() = runTest {
        // Pas de forcage de sortie en mode outils.
        server.enqueue(reponseFinale("abricot" to null))

        analyser()

        assertTrue(!server.takeRequest().body.readUtf8().contains("output_config"))
    }

    @Test
    fun `les jetons de tous les tours s additionnent`() = runTest {
        // Chaque tour se paie.
        server.enqueue(appelDeRecherche("abricot", jetons = 100 to 20))
        server.enqueue(reponseFinale("abricot" to "13039", jetons = 300 to 40))

        assertEquals(TokenUsage(input = 400, output = 60), analyser().recognized().usage)
    }

    @Test
    fun `un tour muet rend le total inconnu`() = runTest {
        // Un tour sans jetons rend le total inconnu.
        server.enqueue(appelDeRecherche("abricot"))
        server.enqueue(reponseFinale("abricot" to "13039", jetons = 300 to 40))

        assertNull(analyser().recognized().usage)
    }

    @Test
    fun `le tour du modele repart tel quel, blocs inconnus compris`() = runTest {
        // Ce que le modele envoie repart intact, champs inconnus compris.
        server.enqueue(appelDeRecherche("abricot", inconnus = true))
        server.enqueue(reponseFinale("abricot" to "13039"))

        analyser()

        server.takeRequest()
        val second = server.takeRequest().body.readUtf8()
        assertTrue(second.contains(""""signature":"sig-de-test""""), second.take(600))
        assertTrue(second.contains(""""champ_que_personne_ne_declare":"garde-moi""""), second.take(600))
    }

    @Test
    fun `une reponse en texte est un echec`() = runTest {
        // Une reponse en texte est un echec.
        server.enqueue(MockResponse().setBody("""{"content":[{"type":"text","text":"Je vois un abricot."}]}"""))

        val outcome = analyser()

        assertEquals(AiError.NothingRecognized, (outcome as RecognitionOutcome.Failed).error)
    }

    @Test
    fun `des recherches sans fin s arretent`() = runTest {
        // Quatre appels au plus : trois recherches et le tour qui conclut.
        repeat(6) { server.enqueue(appelDeRecherche("abricot")) }

        assertTrue(analyser() is RecognitionOutcome.Failed)
        assertEquals(4, server.requestCount)
    }

    @Test
    fun `une cle refusee sort de la boucle`() = runTest {
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":"nope"}"""))

        assertTrue(analyser() is RecognitionOutcome.Failed)
        assertEquals(1, server.requestCount, "inutile d insister sur une cle refusee")
    }

    private suspend fun analyser(): RecognitionOutcome = AnthropicRecognizer(
        api = anthropicApi(aiClient(NetworkLog.Silent, SilentExchanges)),
        prompts = AiPrompts(extract = { "x" }, estimate = { "x" }, deep = { "consigne" }),
        dispatchers = TestDispatchers(UnconfinedTestDispatcher()),
    ).deepRecognize(
        input = RecognitionInput.Text("un abricot"),
        configuration = AiConfiguration(
            provider = AiProvider.ANTHROPIC,
            apiKey = ApiKey("sk-de-test"),
            model = "claude-opus-5",
            baseUrl = server.url("/").toString(),
            deepAnalysis = true,
        ),
        catalogue = CatalogueTool { labels ->
            demandes += labels
            labels.map { LabelCandidates(it, listOfNotNull(CATALOGUE[it])) }
        },
    )

    private fun RecognitionOutcome.recognized() = (this as RecognitionOutcome.Recognized).recognition

    private fun appelDeRecherche(vararg labels: String, jetons: Pair<Int, Int>? = null, inconnus: Boolean = false) =
        MockResponse().setBody(
            """{"content":[""" + inconnus.raisonnement() +
                """{"type":"tool_use","id":"toolu_1","name":"$TOOL_SEARCH",""" +
                inconnus.champInconnu() +
                """"input":{"libelles":[${labels.joinToString(",") { "\"$it\"" }}]}}],""" +
                """"stop_reason":"tool_use"""" + jetons.asUsage() + "}",
        )

    /** Un bloc entier dont ce module ignore le type, signature comprise. */
    private fun Boolean.raisonnement(): String =
        if (this) """{"type":"thinking","thinking":"","signature":"sig-de-test"},""" else ""

    /** Un champ que rien ne declare, pose sur le bloc d appel lui-meme. */
    private fun Boolean.champInconnu(): String = if (this) """"champ_que_personne_ne_declare":"garde-moi",""" else ""

    private fun reponseFinale(vararg lignes: Pair<String, String?>, jetons: Pair<Int, Int>? = null) =
        MockResponse().setBody(
            """{"content":[{"type":"tool_use","id":"toolu_2","name":"$TOOL_SUBMIT",""" +
                """"input":{"items":[${lignes.joinToString(",") { it.asLine() }}]}}]""" +
                jetons.asUsage() + "}",
        )

    private fun Pair<Int, Int>?.asUsage(): String =
        this?.let { ""","usage":{"input_tokens":${it.first},"output_tokens":${it.second}}""" }.orEmpty()

    private fun Pair<String, String?>.asLine(): String =
        """{"label":"$first","quantity":100,"unit":"G","confidence":0.9""" +
            second?.let { ""","reference":"$it"""" }.orEmpty() + "}"

    private companion object {
        val ABRICOT = Food(
            id = FoodId("id-abricot"),
            source = FoodSource.CIQUAL,
            sourceRef = "13039",
            name = "Abricot, pulpe, cru",
            per100g = NutrientValues(kcal = 48.0, protein = 0.9, carbs = 9.0, sugars = 8.6, fat = 0.3, fiber = 2.0),
        )

        val AMANDE = Food(
            id = FoodId("id-amande"),
            source = FoodSource.CIQUAL,
            sourceRef = "15004",
            name = "Amande, sans peau",
            per100g = NutrientValues(kcal = 632.0, protein = 22.6, carbs = 6.4, sugars = 4.3, fat = 53.4, fiber = 12.0),
        )

        /** Une fiche par libellé, pour voir une référence reliée à la mauvaise ligne. */
        val CATALOGUE = mapOf(
            "abricot" to FoodCandidate("13039", ABRICOT),
            "amande" to FoodCandidate("15004", AMANDE),
        )
    }
}
