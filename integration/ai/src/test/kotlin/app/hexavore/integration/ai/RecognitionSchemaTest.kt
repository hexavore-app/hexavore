package app.hexavore.integration.ai

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Ce que le schéma de reconnaissance exige de chaque ligne, dans les deux dialectes et les
 * deux schémas (ordinaire, outil de réponse). Le poids est requis et nullable : Gemini tait
 * ce qui n'est pas requis.
 */
class RecognitionSchemaTest {
    @Test
    fun `le poids est exige au meme titre que la quantite`() {
        // Le poids est requis.
        listOf(true, false).forEach { strict ->
            assertTrue("grams" in requises(ordinaire(strict)), "chemin ordinaire, strict = $strict")
            assertTrue("grams" in requises(outil(strict)), "outil de reponse, strict = $strict")
        }
    }

    @Test
    fun `le poids a le droit de valoir inconnu`() {
        // Et nullable.
        listOf(true, false).forEach { strict ->
            assertTrue(nullable(ordinaire(strict), "grams"), "chemin ordinaire, strict = $strict")
            assertTrue(nullable(outil(strict), "grams"), "outil de reponse, strict = $strict")
        }
    }

    @Test
    fun `Anthropic recoit une union de types, Gemini un drapeau`() {
        // Union pour JSON Schema, `nullable` pour Gemini.
        assertEquals(
            listOf("number", "null"),
            champ(ordinaire(strict = true), "grams")["type"]!!.jsonArray.map { it.jsonPrimitive.content },
        )
        assertEquals("number", champ(ordinaire(strict = false), "grams")["type"]!!.jsonPrimitive.content)
        assertEquals("true", champ(ordinaire(strict = false), "grams")["nullable"]!!.jsonPrimitive.content)
    }

    @Test
    fun `la quantite et l unite restent obligatoires et non nullables`() {
        // Le poids s'ajoute a la quantite et a l'unite.
        val ligne = ordinaire(strict = true)
        assertTrue(setOf("label", "quantity", "unit", "confidence").all { it in requises(ligne) })
        assertTrue(!nullable(ligne, "quantity"))
        assertTrue(!nullable(ligne, "unit"))
    }

    @Test
    fun `la reference reste facultative, elle`() {
        // La reference, elle, reste facultative : l'omettre est une reponse.
        assertTrue("reference" !in requises(outil(strict = true)))
        assertTrue(nullable(outil(strict = true), "reference"))
    }

    private fun ordinaire(strict: Boolean): JsonObject = ligneDe(recognitionSchema(strict))

    private fun outil(strict: Boolean): JsonObject = ligneDe(submitToolSchema(strict))

    private fun ligneDe(schema: JsonObject): JsonObject = schema["properties"]!!
        .jsonObject["items"]!!
        .jsonObject["items"]!!
        .jsonObject

    private fun requises(ligne: JsonObject): Set<String> =
        (ligne["required"] as JsonArray).map { it.jsonPrimitive.content }.toSet()

    private fun champ(ligne: JsonObject, nom: String): JsonObject = ligne["properties"]!!.jsonObject[nom]!!.jsonObject

    /** `null` s'exprime par une union chez l'un, par un drapeau chez l'autre. */
    private fun nullable(ligne: JsonObject, nom: String): Boolean = champ(ligne, nom).let { champ ->
        champ["nullable"]?.jsonPrimitive?.content == "true" ||
            (champ["type"] as? JsonArray)?.any { it.jsonPrimitive.content == "null" } == true
    }
}
