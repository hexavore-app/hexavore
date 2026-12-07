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
 * La même boucle que pour Anthropic, avec les mêmes cas : le comportement ne doit pas
 * dériver. En plus : l'appel dans une part, la réponse en objet, les déclarations
 * enveloppées.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GeminiToolingTest {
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
        assertEquals(ABRICOT.id, outcome.recognized().items.single().chosen?.id)
    }

    @Test
    fun `une reference inventee ne rejoint aucune fiche`() = runTest {
        server.enqueue(appelDeRecherche("abricot"))
        server.enqueue(reponseFinale("abricot" to "99999"))

        assertNull(analyser().recognized().items.single().chosen)
    }

    @Test
    fun `une reference absente laisse la ligne a l estimation`() = runTest {
        server.enqueue(appelDeRecherche("abricot"))
        server.enqueue(reponseFinale("abricot" to null))

        assertNull(analyser().recognized().items.single().chosen)
    }

    @Test
    fun `le modele peut rendre le repas sans chercher`() = runTest {
        server.enqueue(reponseFinale("abricot" to null))

        assertTrue(analyser() is RecognitionOutcome.Recognized)
        assertEquals(emptyList<List<String>>(), demandes)
    }

    @Test
    fun `la reponse d outil repart comme un objet`() = runTest {
        // La reponse d'outil est un objet.
        server.enqueue(appelDeRecherche("abricot"))
        server.enqueue(reponseFinale("abricot" to "13039"))

        analyser()

        server.takeRequest()
        val second = server.takeRequest().body.readUtf8()
        assertTrue(second.contains("\"functionResponse\""), second.take(400))
        assertTrue(
            second.contains(""""response":{"resultats""""),
            "le contenu doit voyager structure et non comme une chaine, or ${second.take(400)}",
        )
    }

    @Test
    fun `les outils partent enveloppes dans functionDeclarations`() = runTest {
        server.enqueue(reponseFinale("abricot" to null))

        analyser()

        val premier = server.takeRequest().body.readUtf8()
        assertTrue(premier.contains("functionDeclarations"), premier.take(400))
        assertTrue(premier.contains(TOOL_SEARCH), premier.take(400))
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
    fun `aucun schema de sortie ne part`() = runTest {
        // Pas de schema de sortie en mode outils.
        server.enqueue(reponseFinale("abricot" to null))

        analyser()

        assertTrue(!server.takeRequest().body.readUtf8().contains("responseSchema"))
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
    fun `le tour du modele repart tel quel, signature comprise`() = runTest {
        // La part repart intacte, signature de pensee comprise.
        server.enqueue(appelDeRecherche("abricot", inconnus = true))
        server.enqueue(reponseFinale("abricot" to "13039"))

        analyser()

        server.takeRequest()
        val second = server.takeRequest().body.readUtf8()
        assertTrue(second.contains(""""champ_que_personne_ne_declare":"garde-moi""""), second.take(600))
    }

    @Test
    fun `le tour rejoue porte le role du modele`() = runTest {
        // Le role est ajoute s'il manque.
        server.enqueue(appelDeRecherche("abricot"))
        server.enqueue(reponseFinale("abricot" to "13039"))

        analyser()

        server.takeRequest()
        val second = server.takeRequest().body.readUtf8()
        assertTrue(second.contains(""""role":"model""""), second.take(600))
    }

    @Test
    fun `une reponse en texte est un echec`() = runTest {
        server.enqueue(
            MockResponse().setBody("""{"candidates":[{"content":{"parts":[{"text":"Je vois un abricot."}]}}]}"""),
        )

        val outcome = analyser()

        assertEquals(AiError.NothingRecognized, (outcome as RecognitionOutcome.Failed).error)
    }

    @Test
    fun `des recherches sans fin s arretent`() = runTest {
        repeat(6) { server.enqueue(appelDeRecherche("abricot")) }

        assertTrue(analyser() is RecognitionOutcome.Failed)
        assertEquals(4, server.requestCount)
    }

    @Test
    fun `une cle refusee sort de la boucle`() = runTest {
        server.enqueue(MockResponse().setResponseCode(403).setBody("""{"error":"nope"}"""))

        assertTrue(analyser() is RecognitionOutcome.Failed)
        assertEquals(1, server.requestCount)
    }

    private suspend fun analyser(): RecognitionOutcome = GeminiRecognizer(
        api = geminiApi(aiClient(NetworkLog.Silent, SilentExchanges)),
        prompts = AiPrompts(extract = { "x" }, estimate = { "x" }, deep = { "consigne" }),
        dispatchers = TestDispatchers(UnconfinedTestDispatcher()),
    ).deepRecognize(
        input = RecognitionInput.Text("un abricot"),
        configuration = AiConfiguration(
            provider = AiProvider.GEMINI,
            apiKey = ApiKey("cle-de-test"),
            model = "gemini-3.7-flash",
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
            """{"candidates":[{"content":{"parts":[{"functionCall":{"name":"$TOOL_SEARCH",""" +
                """"args":{"libelles":[${labels.joinToString(",") { "\"$it\"" }}]}}""" +
                inconnus.champInconnu() +
                """}]}}]""" + jetons.asUsage() + "}",
        )

    /** Un champ que rien ne declare, pose sur la *part* -- la ou vit la signature. */
    private fun Boolean.champInconnu(): String = if (this) ""","champ_que_personne_ne_declare":"garde-moi"""" else ""

    private fun reponseFinale(vararg lignes: Pair<String, String?>, jetons: Pair<Int, Int>? = null) =
        MockResponse().setBody(
            """{"candidates":[{"content":{"parts":[{"functionCall":{"name":"$TOOL_SUBMIT",""" +
                """"args":{"items":[${lignes.joinToString(",") { it.asLine() }}]}}}]}}]""" +
                jetons.asUsage() + "}",
        )

    private fun Pair<Int, Int>?.asUsage(): String = this?.let {
        ""","usageMetadata":{"promptTokenCount":${it.first},"candidatesTokenCount":${it.second}}"""
    }.orEmpty()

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
