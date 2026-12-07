package app.hexavore.domain.food

import app.hexavore.domain.nutrition.NutrientValues
import app.hexavore.domain.resolution.MatchVerdict
import app.hexavore.domain.resolution.verdictFor
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** L'ordre des résultats : une liste mal triée reste plausible, donc seul un test le voit. */
class FoodRankingTest {
    @Test
    fun `pomme rend la pomme avant la pomme de terre`() {
        // A egalite de mot, le nom le plus court passe devant.
        val resultats = FoodRanking.sort(listOf(POMME_DE_TERRE, POMME), "pomme")

        assertEquals(listOf(POMME, POMME_DE_TERRE), resultats)
    }

    @Test
    fun `un accent tape ou omis donne le meme ordre`() {
        assertEquals(
            FoodRanking.sort(listOf(POMME_DE_TERRE, POMME), "pomme"),
            FoodRanking.sort(listOf(POMME_DE_TERRE, POMME), "Pommes"),
        )
    }

    @Test
    fun `ce que l utilisateur mange vraiment passe devant`() {
        // Meme nom, meme longueur : seul l'usage les separe.
        val jamais = ciqual("Riz blanc, cuit, sans sel ajouté", useCount = 0)
        val souvent = ciqual("Riz blanc, cru, sans sel ajouté", useCount = 12)

        assertEquals(listOf(souvent, jamais), FoodRanking.sort(listOf(jamais, souvent), "riz"))
    }

    @Test
    fun `un aliment personnel passe devant une ligne de la table`() {
        val personnel = Food(
            id = FoodId("perso"),
            source = FoodSource.CUSTOM,
            name = "Pâtes de mamie",
            per100g = NutrientValues(kcal = 158.0),
        )
        val reference = ciqual("Pâtes de blé, cuites")

        assertEquals(listOf(personnel, reference), FoodRanking.sort(listOf(reference, personnel), "pates"))
    }

    @Test
    fun `un produit de marque est delibérement devalorise`() {
        // « riz » trouve le riz de la table avant un paquet scanne.
        val marque = Food(
            id = FoodId("off"),
            source = FoodSource.OFF,
            name = "Riz long grain",
            per100g = NutrientValues(kcal = 350.0),
        )
        val reference = ciqual("Riz blanc, cru")

        assertEquals(listOf(reference, marque), FoodRanking.sort(listOf(marque, reference), "riz"))
    }

    @Test
    fun `un nom qui est exactement la requete gagne`() {
        val exact = ciqual("Miel")
        val compose = ciqual("Miel de sapin")

        assertEquals(listOf(exact, compose), FoodRanking.sort(listOf(compose, exact), "miel"))
    }

    @Test
    fun `a egalite l ordre est alphabetique et non celui de la base`() {
        // Un depart d'egalite stable : la liste ne saute pas.
        val a = ciqual("Riz complet, cru")
        val b = ciqual("Riz basmati, cru")

        assertEquals(FoodRanking.sort(listOf(a, b), "riz"), FoodRanking.sort(listOf(b, a), "riz"))
    }

    // --- Le mot entier ------------------------------------------------------

    @Test
    fun `lait rend du lait et non de la laitue`() {
        // Un mot entier bat un prefixe de lettres (« lait » contre « Laitue »).
        val laitue = ciqual("Laitue, crue")
        val lait = ciqual("Lait demi-écrémé, UHT")

        assertEquals(listOf(lait, laitue), FoodRanking.sort(listOf(laitue, lait), "lait"))
    }

    @Test
    fun `le mot entier passe devant ses seules lettres`() {
        val laitue = ciqual("Laitue, crue")
        val cafe = ciqual("Café au lait")

        assertEquals(listOf(cafe, laitue), FoodRanking.sort(listOf(laitue, cafe), "lait"))
    }

    @Test
    fun `pendant qu on ecrit, un nom qui commence par les lettres passe devant`() {
        // Sans mot entier, le prefixe en tete du nom passe devant.
        val laitue = ciqual("Laitue romaine, crue")
        val petitLait = ciqual("Petit-lait")

        assertEquals(listOf(laitue, petitLait), FoodRanking.sort(listOf(petitLait, laitue), "lai"))
    }

    // --- La confiance, et ce qu'elle décide ---------------------------------------

    @Test
    fun `la confiance conserve exactement l ordre du score`() {
        // Score et confiance croissent ensemble : la recherche et le resolveur ne se
        // contredisent pas.
        val candidats = listOf(
            POMME_DE_TERRE,
            POMME,
            ciqual("Compote de pommes"),
            ciqual("Jus de pomme", useCount = 3),
        )

        assertEquals(
            candidats.sortedByDescending { FoodRanking.score(it, "pomme") },
            candidats.sortedByDescending { FoodRanking.confidence(it, "pomme") },
        )
    }

    @Test
    fun `un nom exact se remplit tout seul`() {
        assertEquals(MatchVerdict.AUTOMATIC, verdictFor(FoodRanking.confidence(ciqual("Miel"), "miel")))
    }

    @Test
    fun `un prefixe seul demande une relecture`() {
        val riz = ciqual("Riz blanc, cuit")

        assertEquals(MatchVerdict.REVIEW, verdictFor(FoodRanking.confidence(riz, "riz")))
    }

    @Test
    fun `le meme prefixe sur un aliment deja mange se remplit tout seul`() {
        // L'usage (x1,5) peut faire franchir le seuil.
        val riz = ciqual("Riz blanc, cuit", useCount = 12)

        assertEquals(MatchVerdict.AUTOMATIC, verdictFor(FoodRanking.confidence(riz, "riz")))
    }

    @Test
    fun `un mot perdu dans un long libelle ne donne aucune correspondance`() {
        // « pomme » ne se resout pas seul sur une compote longue.
        val compote = ciqual("Compote de pommes et de poires, allégée en sucres, préemballée")

        assertEquals(MatchVerdict.NONE, verdictFor(FoodRanking.confidence(compote, "pomme")))
    }

    // --- Les noms courants ----------------------------------------------

    @Test
    fun `un nom courant rend la forme qu on mange`() {
        // Le nom courant « riz » fait passer le riz cuit devant le cru.
        val resultats = listOf("riz", "riz blanc").map { FoodRanking.sort(listOf(RIZ_CRU, RIZ_CUIT), it) }

        assertEquals(listOf(listOf(RIZ_CUIT, RIZ_CRU), listOf(RIZ_CUIT, RIZ_CRU)), resultats)
    }

    @Test
    fun `un nom courant se remplit tout seul`() {
        val sansNom = RIZ_CUIT.copy(commonNames = emptySet())

        assertEquals(MatchVerdict.REVIEW, verdictFor(FoodRanking.confidence(sansNom, "riz")))
        assertEquals(MatchVerdict.AUTOMATIC, verdictFor(FoodRanking.confidence(RIZ_CUIT, "riz")))
    }

    @Test
    fun `pendant qu on ecrit, le nom courant passe au palier des lettres`() {
        assertEquals(listOf(RIZ_CUIT, RIZ_CRU), FoodRanking.sort(listOf(RIZ_CRU, RIZ_CUIT), "ri"))
    }

    @Test
    fun `un nom courant ne donne rien a une requete qui ne le nomme pas`() {
        // « cafe sucre » precise « cafe », il ne le nomme pas.
        val sansSucre = ciqual("Café, non instantané, sans sucres ajoutés, prêt à boire")
        val boisson = ciqual(
            "Boisson lactée aromatisée au café, sucrée, au lait partiellement écrémé, non enrichie",
        )
        val cola = ciqual("Cola, sucré, sans caféine")
        val nomme = sansSucre.copy(commonNames = setOf("cafe", "cafe noir"))

        assertEquals(FoodRanking.score(sansSucre, "cafe sucre"), FoodRanking.score(nomme, "cafe sucre"))
        assertEquals(
            FoodRanking.sort(listOf(sansSucre, boisson, cola), "cafe sucre").map { it.name },
            FoodRanking.sort(listOf(nomme, boisson, cola), "cafe sucre").map { it.name },
            "une requete qui ne nomme aucun nom courant se classe comme avant la table",
        )
    }

    @Test
    fun `un nom courant ne retire rien au libelle`() {
        // Le meilleur des noms, sans perdre le libelle.
        assertEquals(
            FoodRanking.score(RIZ_CUIT.copy(commonNames = emptySet()), "riz blanc cuit"),
            FoodRanking.score(RIZ_CUIT, "riz blanc cuit"),
        )
    }

    private fun ciqual(name: String, useCount: Int = 0) = Food(
        id = FoodId(name),
        source = FoodSource.CIQUAL,
        sourceRef = name,
        name = name,
        per100g = NutrientValues(kcal = 100.0),
        useCount = useCount,
    )

    private companion object {
        /** Les deux libelles de l'ANSES, et les noms courants du premier dans la table livree. */
        val RIZ_CUIT = Food(
            id = FoodId("9104"),
            source = FoodSource.CIQUAL,
            sourceRef = "9104",
            name = "Riz blanc, cuit, sans sel ajouté",
            commonNames = setOf("riz", "riz blanc"),
            per100g = NutrientValues(kcal = 155.0),
        )

        val RIZ_CRU = Food(
            id = FoodId("9100"),
            source = FoodSource.CIQUAL,
            sourceRef = "9100",
            name = "Riz blanc, cru",
            per100g = NutrientValues(kcal = 350.0),
        )

        val POMME = Food(
            id = FoodId("pomme"),
            source = FoodSource.CIQUAL,
            name = "Pomme, chair et peau, crue",
            per100g = NutrientValues(kcal = 54.0),
        )

        val POMME_DE_TERRE = Food(
            id = FoodId("patate"),
            source = FoodSource.CIQUAL,
            name = "Pomme de terre à chair farineuse, crue",
            per100g = NutrientValues(kcal = 80.0),
        )
    }
}
