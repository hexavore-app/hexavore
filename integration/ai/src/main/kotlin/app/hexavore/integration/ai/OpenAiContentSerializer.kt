package app.hexavore.integration.ai

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonPrimitive

/**
 * `content` est une chaîne ou un tableau, selon son type JSON ; le type scellé interdit
 * « les deux » et « aucun ». La chaîne dès qu'il n'y a pas d'image : certains relais
 * n'acceptent qu'elle.
 */
internal object OpenAiContentSerializer : KSerializer<OpenAiContent> {
    private val parts = ListSerializer(OpenAiPart.serializer())

    override val descriptor: SerialDescriptor = JsonElement.serializer().descriptor

    override fun serialize(encoder: Encoder, value: OpenAiContent) {
        val json = encoder as JsonEncoder
        json.encodeJsonElement(
            when (value) {
                is OpenAiContent.Text -> JsonPrimitive(value.value)
                is OpenAiContent.Parts -> json.json.encodeToJsonElement(parts, value.value)
            },
        )
    }

    /** Jamais appelé : ce type ne sert qu'aux requêtes. */
    override fun deserialize(decoder: Decoder): OpenAiContent =
        error("Le contenu d un message ne se relit pas : il ne voyage que dans les requetes.")
}
