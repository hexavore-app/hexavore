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
 * La forme du schéma d'estimation, dans les deux dialectes : les six valeurs requises et
 * nullables (Gemini tait ce qui n'est pas requis).
 */
class EstimationSchemaTest {
    @Test
    fun `les six valeurs sont exigees, dans les deux dialectes`() {
        // Les six cles sont requises.
        listOf(true, false).forEach { strict ->
            assertEquals(SIX_ET_LE_LIBELLE, requises(strict), "dialecte strict = $strict")
        }
    }

    @Test
    fun `chaque valeur a le droit de valoir inconnu`() {
        // Et nullables.
        MACROS.forEach { macro ->
            assertTrue(nullable(strict = true, macro), "$macro doit accepter null chez Anthropic")
            assertTrue(nullable(strict = false, macro), "$macro doit accepter null chez Gemini")
        }
    }

    @Test
    fun `Anthropic recoit une union de types, Gemini un drapeau`() {
        // Union pour JSON Schema, `nullable` pour Gemini.
        assertEquals(
            listOf("number", "null"),
            champ(strict = true, "kcal")["type"]!!.jsonArray.map { it.jsonPrimitive.content },
        )
        assertEquals("number", champ(strict = false, "kcal")["type"]!!.jsonPrimitive.content)
        assertEquals("true", champ(strict = false, "kcal")["nullable"]!!.jsonPrimitive.content)
    }

    @Test
    fun `le libelle reste une chaine, et non un nombre qui s ignore`() {
        // Le libelle n'est pas nullable : il rattache l'estimation a sa ligne.
        assertEquals("string", champ(strict = true, "label")["type"]!!.jsonPrimitive.content)
        assertTrue(!nullable(strict = true, "label"))
    }

    @Test
    fun `Gemini ne recoit jamais additionalProperties`() {
        // Pas d'`additionalProperties` pour Gemini.
        assertTrue("additionalProperties" !in estimationSchema(strict = false).toString())
        assertTrue("additionalProperties" in estimationSchema(strict = true).toString())
    }

    private fun aliment(strict: Boolean): JsonObject = estimationSchema(strict)["properties"]!!
        .jsonObject["foods"]!!
        .jsonObject["items"]!!
        .jsonObject

    private fun requises(strict: Boolean): Set<String> =
        (aliment(strict)["required"] as JsonArray).map { it.jsonPrimitive.content }.toSet()

    private fun champ(strict: Boolean, nom: String): JsonObject =
        aliment(strict)["properties"]!!.jsonObject[nom]!!.jsonObject

    /** `null` s'exprime par une union chez l'un, par un drapeau chez l'autre. */
    private fun nullable(strict: Boolean, nom: String): Boolean = champ(strict, nom).let { champ ->
        champ["nullable"]?.jsonPrimitive?.content == "true" ||
            (champ["type"] as? JsonArray)?.any { it.jsonPrimitive.content == "null" } == true
    }

    private companion object {
        val MACROS = listOf("kcal", "protein", "carbs", "sugars", "fat", "fiber")
        val SIX_ET_LE_LIBELLE = (MACROS + "label").toSet()
    }
}
