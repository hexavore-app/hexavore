package app.hexavore.data.food

import app.hexavore.core.testing.firstAfter
import app.hexavore.domain.food.Barcode
import app.hexavore.domain.food.Food
import app.hexavore.domain.food.FoodCategory
import app.hexavore.domain.food.FoodFilter
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.food.FoodSource
import app.hexavore.domain.food.FoodTrait
import app.hexavore.domain.nutrition.NutrientValues
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * Ce que les deux catalogues doivent tenir, joué sur `InMemoryFoodCatalog` et
 * `RoomFoodCatalog` : le vrai fabrique des fiches pas encore copiées, et le faux doit le
 * faire aussi. En JUnit 4, pour Robolectric.
 */
abstract class FoodCatalogContract {
    /**
     * Le catalogue sous test. [stored] est écrit ; [reference] est ce que la table de
     * l'ANSES propose sans l'avoir copié.
     */
    protected abstract fun catalogue(
        stored: List<Food> = emptyList(),
        reference: List<Food> = emptyList(),
    ): FoodCatalogView<*>

    // --- La recherche est un flux ----------------------------------------------

    @Test
    fun `epingler une fiche connue change les resultats sans relancer la recherche`() = runBlocking {
        // Les resultats suivent le catalogue.
        val catalogue = catalogue(stored = listOf(POMME_STOCKEE))

        val apres = catalogue.chercher(POMME).firstAfter(
            write = { catalogue.setFavorite(POMME_STOCKEE.id, true) },
            matching = { it.pomme?.favorite == true },
        )

        assertTrue("l etoile n a pas suivi", apres.pomme!!.favorite)
    }

    @Test
    fun `supprimer une fiche la retire des resultats sans relancer la recherche`() = runBlocking {
        val catalogue = catalogue(stored = listOf(POMME_PERSONNELLE))

        val apres = catalogue.chercher(POMME_PERSONNELLE.name).firstAfter(
            write = { catalogue.delete(POMME_PERSONNELLE.id) },
            matching = { liste -> liste.none { it.id == POMME_PERSONNELLE.id } },
        )

        assertTrue("la fiche supprimee est restee affichee", apres.none { it.id == POMME_PERSONNELLE.id })
    }

    @Test
    fun `verser une fiche au catalogue change les resultats sans relancer la recherche`() = runBlocking {
        val catalogue = catalogue(reference = listOf(POIRE_DE_REFERENCE))
        val propose = catalogue.chercher(POIRE).first().poire!!

        val apres = catalogue.chercher(POIRE).firstAfter(
            write = { catalogue.place(propose) },
            matching = { it.poire?.id == propose.id },
        )

        assertEquals("la fiche versee devrait avoir remplace la proposition", propose.id, apres.poire!!.id)
    }

    // --- La table de reference, et ses identifiants provisoires -----------------

    @Test
    fun `une fiche de reference se trouve sans etre au catalogue`() = runBlocking {
        val catalogue = catalogue(reference = listOf(POIRE_DE_REFERENCE))

        val trouve = catalogue.chercher(POIRE).first().poire!!

        assertEquals(POIRE_DE_REFERENCE.name, trouve.name)
        assertNull("elle ne devrait pas encore etre ecrite", catalogue.byId(trouve.id))
    }

    @Test
    fun `l identifiant d une fiche de reference change a chaque recherche`() = runBlocking {
        // L'identifiant d'une fiche non copiee change a chaque recherche.
        val catalogue = catalogue(reference = listOf(POIRE_DE_REFERENCE))

        val premier = catalogue.chercher(POIRE).first().poire!!.id
        val second = catalogue.chercher(POIRE).first().poire!!.id

        assertNotEquals("un identifiant provisoire ne doit pas se laisser garder", premier, second)
    }

    @Test
    fun `epingler une fiche de reference l ecrit puis l etoile`() = runBlocking {
        // Epingler apres `place`, sur l'identifiant definitif.
        val catalogue = catalogue(reference = listOf(POIRE_DE_REFERENCE))
        val propose = catalogue.chercher(POIRE).first().poire!!

        val apres = catalogue.chercher(POIRE).firstAfter(
            write = {
                val ecrite = catalogue.place(propose)
                catalogue.setFavorite(ecrite.id, true)
            },
            matching = { it.poire?.favorite == true },
        )

        assertTrue("l etoile n a pas suivi", apres.poire!!.favorite)
        assertEquals(listOf(POIRE_DE_REFERENCE.name), catalogue.observeFavorites().first().map { it.name })
    }

    @Test
    fun `verser deux fois la meme fiche de reference n en fait pas deux`() = runBlocking {
        // Le rapprochement se fait par (source, source_ref).
        val catalogue = catalogue(reference = listOf(POIRE_DE_REFERENCE))

        val premiere = catalogue.place(catalogue.chercher(POIRE).first().poire!!)
        val seconde = catalogue.place(catalogue.chercher(POIRE).first().poire!!)

        assertEquals("la fiche a ete recopiee sous un second identifiant", premiere.id, seconde.id)
        assertEquals(1, catalogue.chercher(POIRE).first().count { it.sourceRef == CODE_POIRE })
    }

    @Test
    fun `verser une fiche deja connue ne defait pas ses compteurs`() = runBlocking {
        val connue = POMME_STOCKEE.copy(useCount = 7, favorite = true)
        val catalogue = catalogue(stored = listOf(connue), reference = listOf(POMME_DE_REFERENCE))

        val rendue = catalogue.place(POMME_DE_REFERENCE.copy(id = FoodId("provisoire")))

        assertEquals("les usages ont ete remis a zero", 7, rendue.useCount)
        assertTrue("l etoile a ete perdue", rendue.favorite)
    }

    @Test
    fun `une fiche deja copiee n apparait pas deux fois`() = runBlocking {
        val catalogue = catalogue(stored = listOf(POMME_STOCKEE), reference = listOf(POMME_DE_REFERENCE))

        val trouve = catalogue.chercher(POMME).first()

        assertEquals("le doublon table / catalogue n a pas ete ecarte", 1, trouve.count { it.sourceRef == CODE_POMME })
        assertEquals(POMME_STOCKEE.id, trouve.pomme!!.id)
    }

    // --- Le code-barres --------------------------------------------------------

    @Test
    fun `un produit en cache se retrouve par son code-barres`() = runBlocking {
        // Le second scan ne touche pas le reseau.
        val catalogue = catalogue(stored = listOf(JUS_EN_CACHE))

        assertEquals(JUS_EN_CACHE.id, catalogue.byBarcode(CODE_JUS)?.id)
    }

    @Test
    fun `un code-barres inconnu ne rend rien`() = runBlocking {
        val catalogue = catalogue(stored = listOf(JUS_EN_CACHE))

        assertNull(catalogue.byBarcode(requireNotNull(Barcode.of("3017620422003"))))
    }

    @Test
    fun `une fiche de la table de l ANSES ne repond jamais a un scan`() = runBlocking {
        // Une collision impossible en pratique, mais pas par regle : elle fait tomber la
        // clause qui ecarte CIQUAL si elle disparait.
        val catalogue = catalogue(stored = listOf(POMME_STOCKEE.copy(sourceRef = CODE_JUS.value)))

        assertNull(catalogue.byBarcode(CODE_JUS))
    }

    @Test
    fun `un aliment personnel passe devant un produit en cache`() = runBlocking {
        // Une fiche personnelle et un produit en cache sous le meme code : la personnelle
        // gagne.
        val catalogue = catalogue(stored = listOf(JUS_EN_CACHE, JUS_PERSONNEL))

        assertEquals(JUS_PERSONNEL.id, catalogue.byBarcode(CODE_JUS)?.id)
    }

    @Test
    fun `le cache retient sa date et son etat liquide`() = runBlocking {
        // `isLiquid` et `fetchedAt` survivent a l'aller-retour.
        val catalogue = catalogue(stored = listOf(JUS_EN_CACHE))

        val relu = catalogue.byBarcode(CODE_JUS)
        assertEquals(RECUPERE_LE, relu?.fetchedAt)
        assertEquals(true, relu?.isLiquid)
    }

    @Test
    fun `un aliment qui n a pas ete recupere n a ni date ni etat liquide`() = runBlocking {
        // `null`, pas `false`.
        val catalogue = catalogue(stored = listOf(POMME_STOCKEE))

        val relue = catalogue.byId(POMME_STOCKEE.id)
        assertNull(relue?.fetchedAt)
        assertNull("« on ne sait pas » n est pas « solide »", relue?.isLiquid)
    }

    // --- Les autres lectures ---------------------------------------------------

    @Test
    fun `une fiche jamais servie n est pas dans les recents`() = runBlocking {
        val catalogue = catalogue(stored = listOf(POMME_STOCKEE))

        assertTrue(catalogue.observeRecent(RECENTS).first().isEmpty())
    }

    @Test
    fun `noter un usage la fait entrer dans les recents`() = runBlocking {
        val catalogue = catalogue(stored = listOf(POMME_STOCKEE))

        catalogue.remember(listOf(POMME_STOCKEE), CONSOMME_LE)

        val recents = catalogue.observeRecent(RECENTS).first()
        assertEquals(listOf(POMME_STOCKEE.id), recents.map { it.id })
        assertEquals("l usage n a pas ete compte", 1, recents.single().useCount)
    }

    @Test
    fun `noter l usage d une fiche de reference l ecrit d abord`() = runBlocking {
        // La fiche avant l'entree qui la cite.
        val catalogue = catalogue(reference = listOf(POIRE_DE_REFERENCE))
        val propose = catalogue.chercher(POIRE).first().poire!!

        catalogue.remember(listOf(propose), CONSOMME_LE)

        assertEquals(listOf(POIRE_DE_REFERENCE.name), catalogue.observeRecent(RECENTS).first().map { it.name })
    }

    @Test
    fun `depingler retire des favoris et de l affichage`() = runBlocking {
        val catalogue = catalogue(stored = listOf(POMME_STOCKEE.copy(favorite = true)))

        catalogue.setFavorite(POMME_STOCKEE.id, false)

        assertTrue(catalogue.observeFavorites().first().isEmpty())
        assertFalse(catalogue.chercher(POMME).first().pomme!!.favorite)
    }

    @Test
    fun `une valeur inconnue le reste d un bout a l autre`() = runBlocking {
        // Inconnu reste inconnu.
        val catalogue = catalogue(stored = listOf(POMME_STOCKEE))

        val relue = catalogue.byId(POMME_STOCKEE.id)

        assertNull("des fibres inconnues ne sont pas zero gramme de fibres", relue?.per100g?.fiber)
        assertEquals(PROTEINES_POMME, relue?.per100g?.protein!!, 0.0)
    }

    @Test
    fun `une recherche vide ne rend rien`() = runBlocking {
        val catalogue = catalogue(stored = listOf(POMME_STOCKEE), reference = listOf(POIRE_DE_REFERENCE))

        assertTrue(catalogue.chercher("").first().isEmpty())
    }

    @Test
    fun `les accents et la casse sont sans effet des deux cotes`() = runBlocking {
        val catalogue = catalogue(reference = listOf(CREME_BRULEE))

        val sansAccents = catalogue.chercher("creme brulee rayon frais").first()
        val avecAccents = catalogue.chercher("Crème Brûlée, rayon frais").first()

        assertEquals(1, sansAccents.count { it.sourceRef == CODE_CREME })
        assertEquals(1, avecAccents.count { it.sourceRef == CODE_CREME })
    }

    // --- Le bandeau de pastilles -----------------------------------------------

    @Test
    fun `une pastille de rayon filtre les resultats`() = runBlocking {
        val catalogue = catalogue(reference = listOf(POMME_DE_REFERENCE, CREME_BRULEE))

        val fruits = catalogue.parcourir(FRUITS).first()

        assertTrue("la pomme est un fruit", fruits.any { it.sourceRef == CODE_POMME })
        assertTrue("une creme brulee n'est pas un fruit", fruits.none { it.sourceRef == CODE_CREME })
    }

    @Test
    fun `une pastille seule et un champ vide listent des aliments`() = runBlocking {
        // Le mode parcours.
        val catalogue = catalogue(reference = listOf(POMME_DE_REFERENCE))

        assertTrue(catalogue.parcourir(FRUITS).first().isNotEmpty())
    }

    @Test
    fun `deux rayons se cumulent en OU`() = runBlocking {
        val catalogue = catalogue(reference = listOf(POMME_DE_REFERENCE, CREME_BRULEE))
        val deux = FoodFilter(categories = setOf(FoodCategory.FRUITS, FoodCategory.PRODUITS_LAITIERS))

        val trouve = catalogue.parcourir(deux).first()

        assertTrue("le fruit a disparu", trouve.any { it.sourceRef == CODE_POMME })
        assertTrue("le produit laitier a disparu", trouve.any { it.sourceRef == CODE_CREME })
    }

    @Test
    fun `une qualite se pose en ET par-dessus un rayon`() = runBlocking {
        // « Favori + Fruits » : les fruits epingles.
        val epinglee = POMME_STOCKEE.copy(favorite = true)
        val catalogue = catalogue(stored = listOf(epinglee), reference = listOf(POIRE_DE_REFERENCE))
        val favorisFruits = FoodFilter(setOf(FoodCategory.FRUITS), setOf(FoodTrait.FAVORITE))

        val trouve = catalogue.parcourir(favorisFruits).first()

        assertEquals(listOf(POMME_STOCKEE.id), trouve.map { it.id })
    }

    @Test
    fun `une qualite ecarte ce qui n a pas ete verse au catalogue`() = runBlocking {
        // Une ligne de l'ANSES non copiee n'est pas personnelle.
        val catalogue = catalogue(stored = listOf(POMME_PERSONNELLE), reference = listOf(POIRE_DE_REFERENCE))

        val miennes = catalogue.parcourir(FoodFilter(traits = setOf(FoodTrait.PERSONAL))).first()

        assertEquals(listOf(POMME_PERSONNELLE.id), miennes.map { it.id })
    }

    @Test
    fun `un aliment personnel ne porte aucun rayon`() = runBlocking {
        // Un aliment personnel n'a pas de rayon.
        val catalogue = catalogue(stored = listOf(POMME_PERSONNELLE))

        assertNull(catalogue.byId(POMME_PERSONNELLE.id)?.category)
        assertTrue(catalogue.parcourir(FRUITS).first().none { it.id == POMME_PERSONNELLE.id })
    }

    @Test
    fun `le rayon accompagne une fiche versee au catalogue`() = runBlocking {
        // Le rayon d'une fiche copiee se relit dans la reference.
        val catalogue = catalogue(reference = listOf(POMME_DE_REFERENCE))
        catalogue.place(catalogue.chercher(POMME).first().pomme!!)

        val apres = catalogue.parcourir(FRUITS).first()

        assertTrue("la fiche copiee a perdu son rayon", apres.any { it.sourceRef == CODE_POMME })
        assertEquals(FoodCategory.FRUITS, catalogue.chercher(POMME).first().pomme!!.category)
    }

    @Test
    fun `les pastilles filtrent aussi les recents et les favoris`() = runBlocking {
        val catalogue = catalogue(stored = listOf(POMME_STOCKEE, POMME_PERSONNELLE))
        catalogue.remember(listOf(POMME_STOCKEE, POMME_PERSONNELLE), CONSOMME_LE)

        val recents = catalogue.observeRecent(RECENTS).first()

        // La fiche porte sa categorie.
        assertEquals(FoodCategory.FRUITS, recents.first { it.id == POMME_STOCKEE.id }.category)
        assertNull(recents.first { it.id == POMME_PERSONNELLE.id }.category)
        assertEquals(listOf(POMME_STOCKEE.id), recents.filter(FRUITS::matches).map { it.id })
    }

    @Test
    fun `sans pastille et sans mot, rien ne sort`() = runBlocking {
        // Sans requete ni filtre, rien.
        val catalogue = catalogue(stored = listOf(POMME_STOCKEE), reference = listOf(POIRE_DE_REFERENCE))

        assertTrue(catalogue.chercher("").first().isEmpty())
    }

    // --- Outillage -------------------------------------------------------------

    /** Le parcours demande une limite large : « Fruits » rend 191 lignes côté Room. */
    private fun FoodCatalogView<*>.parcourir(filter: FoodFilter): Flow<List<Food>> = search("", filter, PARCOURS)

    private fun FoodCatalogView<*>.chercher(query: String, filter: FoodFilter = FoodFilter.NONE): Flow<List<Food>> =
        search(query, filter, RESULTATS)

    private val List<Food>.pomme: Food? get() = firstOrNull { it.sourceRef == CODE_POMME }

    private val List<Food>.poire: Food? get() = firstOrNull { it.sourceRef == CODE_POIRE }

    protected companion object {
        /** De vraies lignes de la table livrée, que chaque sous-classe vérifie. */
        const val CODE_POMME = "13039"
        const val CODE_POIRE = "13037"
        const val CODE_CREME = "39213"

        const val POMME = "pomme chair et peau crue"
        const val POIRE = "poire chair et peau crue"

        /** Le catalogue local suffit à porter la fiche : la référence n'en a pas besoin. */
        val POIRE_DE_REFERENCE = Food(
            id = FoodId("provisoire-poire"),
            source = FoodSource.CIQUAL,
            sourceRef = CODE_POIRE,
            name = "Poire, chair et peau, crue",
            category = FoodCategory.FRUITS,
            per100g = NutrientValues(kcal = 56.6),
        )

        val POMME_DE_REFERENCE = Food(
            id = FoodId("provisoire-pomme"),
            source = FoodSource.CIQUAL,
            sourceRef = CODE_POMME,
            name = "Pomme, chair et peau, crue",
            category = FoodCategory.FRUITS,
            per100g = NutrientValues(kcal = 54.0),
        )

        /** Un autre rayon, pour éprouver que le filtre écarte vraiment. */
        val CREME_BRULEE = Food(
            id = FoodId("provisoire-creme"),
            source = FoodSource.CIQUAL,
            sourceRef = CODE_CREME,
            name = "Crème brûlée, rayon frais",
            category = FoodCategory.PRODUITS_LAITIERS,
            per100g = NutrientValues(kcal = 269.0),
        )

        val FRUITS = FoodFilter(categories = setOf(FoodCategory.FRUITS))

        const val PROTEINES_POMME = 0.3

        /** La même pomme, déjà copiée — avec des fibres **inconnues**, exprès. */
        val POMME_STOCKEE = POMME_DE_REFERENCE.copy(
            id = FoodId("f-pomme"),
            per100g = NutrientValues(kcal = 54.0, protein = PROTEINES_POMME, fiber = null),
        )

        /** Une fiche personnelle, sans rayon. */
        val POMME_PERSONNELLE = Food(
            id = FoodId("f-pomme-de-mamie"),
            source = FoodSource.CUSTOM,
            sourceRef = null,
            name = "Pommes de mamie",
            category = null,
            per100g = NutrientValues(kcal = 60.0),
        )

        /** Un vrai code-barres, à clé de contrôle valide. */
        val CODE_JUS: Barcode = requireNotNull(Barcode.of("5449000000996"))

        val RECUPERE_LE: Instant = Instant.parse("2026-08-09T08:30:00Z")

        val JUS_EN_CACHE = Food(
            id = FoodId("f-jus-off"),
            source = FoodSource.OFF,
            sourceRef = CODE_JUS.value,
            name = "Boisson gazeuse",
            brand = "Une marque",
            per100g = NutrientValues(kcal = 42.0),
            isLiquid = true,
            fetchedAt = RECUPERE_LE,
        )

        /** Le même code, saisi à la main hors ligne. Les deux cohabitent, et c'est lui qui gagne. */
        val JUS_PERSONNEL = Food(
            id = FoodId("f-jus-a-moi"),
            source = FoodSource.CUSTOM,
            sourceRef = CODE_JUS.value,
            name = "Ma boisson",
            per100g = NutrientValues(kcal = 40.0),
        )

        val CONSOMME_LE: Instant = Instant.parse("2026-08-10T12:00:00Z")

        const val RECENTS = 20
        const val RESULTATS = 50

        /** Assez large pour que « Fruits » rende les 191 fruits de la table livrée. */
        const val PARCOURS = 1_000
    }
}
