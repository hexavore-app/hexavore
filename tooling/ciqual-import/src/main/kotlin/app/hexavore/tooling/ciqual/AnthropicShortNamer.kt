package app.hexavore.tooling.ciqual

import app.hexavore.domain.language.ContentLanguage
import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.models.messages.MessageCreateParams

/**
 * Les titres courts, demandés à Claude une fois, hors de l'application : le résultat est un
 * fichier versionné. La clé est passée à l'invocation, écrite nulle part.
 *
 * @param model l'identifiant du modèle, relevé, jamais écrit de mémoire.
 * @param language la langue des libellés et des titres : une consigne dans une autre langue
 *   rendrait des titres dans la sienne.
 */
internal class AnthropicShortNamer(
    apiKey: String,
    private val model: String,
    private val language: ContentLanguage,
    private val client: AnthropicClient = AnthropicOkHttpClient.builder().apiKey(apiKey).build(),
) : ShortNamer {
    override fun shorten(labels: List<LongLabel>): Map<String, String> {
        val params = MessageCreateParams.builder()
            .model(model)
            .maxTokens(MAX_TOKENS)
            .system(language.systemPrompt)
            .addUserMessage(labels.joinToString("\n") { "${it.code}\t${it.name}" })
            .build()

        val answer = client.messages().create(params).content()
            .mapNotNull { block -> block.text().orElse(null)?.text() }
            .joinToString("\n")

        return parseShortNames(answer)
    }

    private companion object {
        /**
         * Large : une reponse tronquee perdrait le lot, et les jetons non produits ne se
         * paient pas.
         */
        const val MAX_TOKENS = 8_000L

        /** La consigne, ici et non dans un asset : elle n'a rien à faire dans l'APK. */
        val FRENCH_PROMPT =
            """
            Tu raccourcis des libelles d'aliments de la table CIQUAL de l'ANSES.

            Chaque ligne recue porte un code, une tabulation, puis le libelle publie.
            Reponds une ligne par aliment : le meme code, une tabulation, le titre court.
            Rien d'autre -- ni preambule, ni numerotation, ni ligne de commentaire.

            Le titre court doit :
            - nommer l'aliment tel qu'une personne le dirait a table ;
            - tenir en ${ShortNamesCsv.MAX_LENGTH} caracteres au plus, et rester plus court que le libelle ;
            - garder ce qui distingue cette fiche d'une autre du meme aliment -- la cuisson,
              la teneur en matiere grasse, le fait qu'il soit cru, en conserve ou sucre ;
            - abandonner ce qui ne distingue rien : « sans precision sur le rayon »,
              « aliment moyen », « tout type de », les repetitions du nom generique.
            - garder les accents, et commencer par une majuscule.

            Exemples :
            Poulet, blanc, sans peau, cuit au four, sans matiere grasse ajoutee -> Blanc de poulet au four
            Specialite de fruits, tout type de fruits, sans sucres ajoutes, preemballee -> Specialite de fruits sans sucres
            Yaourt ou specialite laitiere, nature, au lait entier -> Yaourt nature au lait entier

            Si un libelle ne peut pas etre raccourci sans mentir, omets sa ligne.
            Une omission se corrige a la main ; un titre qui designe un autre aliment
            passe inapercu.
            """.trimIndent()

        /**
         * Le pendant anglais, ecrit et non traduit : les libelles anglais de l'ANSES sont
         * deja plus courts.
         */
        val ENGLISH_PROMPT =
            """
            You shorten food labels from the French ANSES CIQUAL table, whose English
            labels you are given.

            Each line you receive carries a code, a tab, then the published label.
            Answer one line per food: the same code, a tab, the short title.
            Nothing else -- no preamble, no numbering, no comment line.

            The short title must:
            - name the food the way someone would say it at the table;
            - fit in ${'$'}{ShortNamesCsv.MAX_LENGTH} characters, and stay shorter than the label;
            - keep what tells this entry apart from another of the same food -- how it is
              cooked, its fat content, whether it is raw, canned or sweetened;
            - drop what tells nothing apart: "unspecified", "average food",
              "all types of", repetitions of the generic name;
            - start with a capital letter.

            Examples:
            Chicken, breast, skinless, oven-cooked, without added fat -> Oven-cooked chicken breast
            Fruit preparation, all types of fruit, no added sugar, prepacked -> Fruit preparation, no sugar
            Yoghurt or dairy speciality, plain, whole milk -> Plain whole-milk yoghurt

            If a label cannot be shortened without lying, omit its line.
            An omission is fixed by hand; a title that names another food goes unnoticed.
            """.trimIndent()

        /** Sans branche `else` : une langue de plus ne compile pas sans sa consigne. */
        val ContentLanguage.systemPrompt: String
            get() = when (this) {
                ContentLanguage.FRENCH -> FRENCH_PROMPT
                ContentLanguage.ENGLISH -> ENGLISH_PROMPT
            }
    }
}

/**
 * La réponse, sans croire le modèle : une ligne sans tabulation est ignorée. [ShortNames]
 * écarte ensuite les codes non demandés et les titres qui ne raccourcissent rien.
 */
internal fun parseShortNames(answer: String): Map<String, String> = answer
    .lineSequence()
    .mapNotNull { line ->
        val separator = line.indexOf('\t')
        if (separator <= 0) null else line.take(separator).trim() to line.drop(separator + 1).trim()
    }
    .filter { (code, title) -> code.isNotEmpty() && title.isNotEmpty() }
    .toMap()
