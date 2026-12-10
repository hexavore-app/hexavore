package app.hexavore.tooling.ciqual

import app.hexavore.domain.food.FoodCategory
import app.hexavore.domain.language.ContentLanguage

/** Une teneur dont l'écriture n'est reconnue par aucune règle du parseur. */
internal data class UnrecognisedValue(val foodCode: String, val constCode: String, val raw: String) {
    override fun toString(): String = "aliment $foodCode, constituant $constCode : [$raw]"
}

/** Ce que l'archive contient, une fois lue et interprétée. */
internal data class CiqualTable(val foods: List<CiqualFood>, val unrecognised: List<UnrecognisedValue>)

/**
 * Trois fichiers croisés en une fiche par aliment. Les constituants sont vérifiés avant
 * tout.
 */
internal class CiqualReader(private val archive: CiqualArchive) {
    fun read(): CiqualTable {
        verifyConstituents()
        val groups = ContentLanguage.entries.associateWith { readGroups(it) }
        // Les intitules francais : la table des rayons est ecrite en francais.
        verifyCategories(groups.getValue(ContentLanguage.FRENCH))
        val names = readFoods(groups)
        val (nutrients, unrecognised) = readCompositions(names.keys)

        val foods =
            names.map { (code, identity) ->
                CiqualFood(
                    code = code,
                    labels = identity.labels,
                    category = identity.category,
                    nutrients = nutrients[code].orEmpty(),
                )
            }
        return CiqualTable(foods.sortedBy { it.code }, unrecognised)
    }

    /**
     * Les numéros de constituants : une renumérotation remplirait les lipides avec autre
     * chose.
     */
    private fun verifyConstituents() {
        val labels = mutableMapOf<String, String>()
        archive.constituents { record ->
            val code = record["const_code"].orEmpty()
            if (Nutrient.byCode(code) != null) labels[code] = record["const_nom_fr"].orEmpty()
        }

        val drifted =
            Nutrient.entries.filter { labels[it.constCode] != it.expectedLabel }.map {
                "  ${it.name} (code ${it.constCode}) : attendu [${it.expectedLabel}], lu [${labels[it.constCode]}]"
            }

        if (drifted.isNotEmpty()) {
            error(
                buildString {
                    appendLine("Les codes de constituants CIQUAL ne portent plus les memes intitules :")
                    drifted.forEach { appendLine(it) }
                    appendLine()
                    append("Verifier const_*.xml et corriger Nutrient.kt avant de regenerer la base.")
                },
            )
        }
    }

    /** Le sous-groupe d'un aliment, le groupe en repli. */
    private fun readGroups(language: ContentLanguage): Map<String, String> {
        val field = language.field
        val names = mutableMapOf<String, String>()
        archive.groups { record ->
            record["alim_grp_code"]?.let { names.putIfAbsent(it, record["alim_grp_nom_$field"].orEmpty()) }
            record["alim_ssgrp_code"]?.let { names.putIfAbsent(it, record["alim_ssgrp_nom_$field"].orEmpty()) }
        }
        return names.filterValues { it.isNotBlank() && it != "-" }
    }

    /**
     * La table des rayons contre l'ANSES : un code renuméroté ou un sous-groupe ajouté
     * arrête l'import.
     */
    private fun verifyCategories(groups: Map<String, String>) {
        val drifted = CiqualCategories.drifted(groups)
        val unknown = groups.keys.filterNot { CiqualCategories.knows(it) }.sorted().map {
            "  $it : [${groups[it]}] -- sous-groupe inconnu de la table des rayons"
        }
        if (drifted.isEmpty() && unknown.isEmpty()) return

        error(
            buildString {
                appendLine("La nomenclature CIQUAL ne correspond plus a la table des rayons :")
                (drifted + unknown).forEach(::appendLine)
                appendLine()
                appendLine("Un rayon faux se voit chez l'utilisateur, pas ici : un aliment sort")
                appendLine("sous une pastille a laquelle il n'appartient pas, ou sous aucune.")
                appendLine()
                append("Arbitrer chaque ligne dans CiqualCategories, puis incrementer sa VERSION.")
            },
        )
    }

    /** Les identités ; une fiche n'entre que nommée dans toutes les langues. */
    private fun readFoods(groups: Map<ContentLanguage, Map<String, String>>): Map<String, FoodIdentity> {
        val labels = ContentLanguage.entries.associateWith { language ->
            readLabels(language, groups.getValue(language))
        }
        val categories = readCategories()
        val named = labels.values.map { it.keys }.reduce { shared, next -> shared intersect next }

        return categories
            .filterKeys { it in named }
            .mapValues { (code, category) ->
                FoodIdentity(
                    labels = labels.mapValues { (_, byCode) -> byCode.getValue(code) },
                    category = category,
                )
            }
    }

    private fun readLabels(language: ContentLanguage, groups: Map<String, String>): Map<String, CiqualLabel> {
        val field = language.field
        val labels = linkedMapOf<String, CiqualLabel>()
        archive.foods { record ->
            val code = record["alim_code"].orEmpty()
            val name = record["alim_nom_$field"].orEmpty()
            if (code.isBlank() || name.isBlank()) return@foods
            labels[code] =
                CiqualLabel(
                    name = name,
                    groupName = groups[record["alim_ssgrp_code"]] ?: groups[record["alim_grp_code"]],
                )
        }
        return labels
    }

    /** Le rayon de chaque aliment : il ne dépend d'aucune langue, seulement des codes. */
    private fun readCategories(): Map<String, FoodCategory?> {
        val categories = linkedMapOf<String, FoodCategory?>()
        archive.foods { record ->
            val code = record["alim_code"].orEmpty()
            if (code.isBlank()) return@foods
            categories[code] = CiqualCategories.of(record["alim_ssgrp_code"], record["alim_grp_code"])
        }
        return categories
    }

    /** Les teneurs retenues. L'inconnu n'est pas stocké : l'absence de clé l'est. */
    private fun readCompositions(
        known: Set<String>,
    ): Pair<Map<String, Map<Nutrient, Double>>, List<UnrecognisedValue>> {
        val values = mutableMapOf<String, MutableMap<Nutrient, Double>>()
        val unrecognised = mutableListOf<UnrecognisedValue>()

        archive.compositions { record ->
            val code = record["alim_code"].orEmpty()
            val nutrient = Nutrient.byCode(record["const_code"].orEmpty())
            if (nutrient == null || code !in known) return@compositions

            when (val value = CiqualValueParser.parse(record["teneur"])) {
                is CiqualValue.Known -> values.getOrPut(code) { mutableMapOf() }[nutrient] = value.amount
                CiqualValue.Unknown -> Unit
                is CiqualValue.Unrecognised ->
                    unrecognised += UnrecognisedValue(code, nutrient.constCode, value.raw)
            }
        }
        return values to unrecognised
    }

    private data class FoodIdentity(val labels: Map<ContentLanguage, CiqualLabel>, val category: FoodCategory?)
}

/**
 * Le suffixe de langue de l'ANSES (`fr`, `eng`). Exhaustif : une langue ajoutée ne compile
 * pas avant vérification.
 */
private val ContentLanguage.field: String
    get() = when (this) {
        ContentLanguage.FRENCH -> "fr"
        ContentLanguage.ENGLISH -> "eng"
    }
