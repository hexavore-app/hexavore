package app.hexavore.data.food

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.hexavore.core.database.HexavoreDatabase
import app.hexavore.core.database.ciqual.CiqualDatabase
import app.hexavore.core.testing.FixedClock
import app.hexavore.core.testing.FixedLanguage
import app.hexavore.core.testing.SequentialIdGenerator
import app.hexavore.core.testing.TestDispatchers
import app.hexavore.domain.food.Food
import app.hexavore.domain.food.FoodFilter
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.language.ContentLanguage
import app.hexavore.domain.nutrition.Macro
import app.hexavore.domain.resolution.MatchVerdict
import app.hexavore.domain.usecase.ResolveFoodLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

/** Le contrat joué sur Room et sur la table de l'ANSES **livrée**, sous Robolectric. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [ROBOLECTRIC_SDK])
class RoomFoodCatalogTest : FoodCatalogContract() {
    private val bases = mutableListOf<HexavoreDatabase>()

    @After
    fun fermer() = bases.forEach { it.close() }

    override fun catalogue(stored: List<Food>, reference: List<Food>): FoodCatalogView<*> {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val base = Room
            .inMemoryDatabaseBuilder(context, HexavoreDatabase::class.java)
            .build()
            .also(bases::add)

        val ciqual = CiqualDatabase(context)
        reference.forEach { ciqual.verifier(it) }

        val catalogue = RoomFoodCatalog(
            dao = base.foodDao(),
            marks = base.foodMarksDao(),
            ciqual = ciqual,
            // En francais, comme les libelles des fiches de reference.
            languages = FixedLanguage(),
            ids = SequentialIdGenerator("provisoire"),
            clock = FixedClock(MAINTENANT),
            dispatchers = TestDispatchers(Dispatchers.IO),
        )
        runBlocking { stored.forEach { catalogue.save(it) } }
        return FoodCatalogView(catalogue, RoomBarcodeLookup(base.foodDao(), TestDispatchers(Dispatchers.IO)))
    }

    /**
     * Vérifie que la fiche de référence existe dans la table livrée : sinon les cas
     * passeraient sur un décor vide.
     */
    private fun CiqualDatabase.verifier(attendu: Food) {
        val code = checkNotNull(attendu.sourceRef) { "une fiche de reference porte un code CIQUAL" }
        val ligne = byCode(code, ContentLanguage.FRENCH.tag)
        checkNotNull(ligne) { "le code $code n'est plus dans la table livree : la fixture est perimee" }
        check(ligne.name == attendu.name) {
            "l intitule du code $code a change : attendu [${attendu.name}], lu [${ligne.name}]"
        }
    }

    @Test
    fun `la table livree contient bien ce que le contrat lui demande`() {
        catalogue(reference = listOf(POMME_DE_REFERENCE, POIRE_DE_REFERENCE, CREME_BRULEE))
    }

    /**
     * Le titre court, du CSV versionné au modèle : la couture entière. Le code est l'une
     * des lignes écrites à la main.
     */
    @Test
    fun `un titre court du fichier livre remonte jusqu au modele`() {
        val ligne = livree(CODE_AVEC_TITRE)

        checkNotNull(ligne) { "le code $CODE_AVEC_TITRE n'est plus dans la table livree : la fixture est perimee" }
        assertEquals("Poulet viande rôtie/cuite au four", ligne.shortName)
        assertEquals("le libelle d'origine ne bouge pas", "Poulet, cuisse, viande rôtie/cuite au four", ligne.name)
    }

    /** Un libellé lisible n'a pas de titre court. */
    @Test
    fun `une fiche sans titre court en rend aucun`() {
        val ligne = livree(CODE_SANS_TITRE)

        checkNotNull(ligne) { "le code $CODE_SANS_TITRE n'est plus dans la table livree : la fixture est perimee" }
        assertNull(ligne.shortName)
    }

    /**
     * Une teneur complétée, du `completions.csv` au modèle, marquée. Les câpres, sans
     * énergie publiée.
     */
    @Test
    fun `une teneur completee du fichier livre remonte marquee`() {
        val ligne = livree(CODE_COMPLETE)

        checkNotNull(ligne) { "le code $CODE_COMPLETE n'est plus dans la table livree : la fixture est perimee" }
        assertNull("l ANSES ne determine pas cette energie", ligne.kcal100)
        assertEquals(39.0, ligne.estimated.kcal100)

        val food = ligne.toDomain(FoodId("provisoire"), emptyList())
        assertEquals("la completion comble le trou a l affichage", 39.0, food.per100g.kcal)
        assertEquals("et la fiche dit d ou elle vient", setOf(Macro.CALORIES), food.estimated)
    }

    /** L'énergie d'une eau-de-vie complétée compte son alcool, pris d'un parent mesuré. */
    @Test
    fun `une eau-de-vie completee porte l energie de son alcool`() {
        val calvados = checkNotNull(livree(CODE_CALVADOS)) { "le code $CODE_CALVADOS n'est plus dans la table livree" }
        val pastis = checkNotNull(livree(CODE_PASTIS_ALLONGE)) { "le code $CODE_PASTIS_ALLONGE n'est plus livre" }

        assertNull("l ANSES ne determine pas cette energie", calvados.kcal100)
        assertEquals("celle de l eau-de-vie de vin, au meme degre", 222.0, calvados.estimated.kcal100)
        assertEquals("celle du pastis, divisee par six", 46.0, pastis.estimated.kcal100)
    }

    /** Ce que l'ANSES publie n'est ni marqué ni remplacé. */
    @Test
    fun `une teneur mesuree n est ni marquee ni remplacee`() {
        val ligne = livree(CODE_COMPLETE)!!

        val food = ligne.toDomain(FoodId("provisoire"), emptyList())

        assertEquals("les fibres sont mesurees", ligne.fiber100, food.per100g.fiber)
        assertEquals("et rien d autre que l energie n est marque", setOf(Macro.CALORIES), food.estimated)
    }

    /** La table livrée, en français. */
    private fun livree(code: String, language: ContentLanguage = ContentLanguage.FRENCH) =
        CiqualDatabase(ApplicationProvider.getApplicationContext()).byCode(code, language.tag)

    /**
     * La même fiche dans les deux langues, mêmes teneurs. Libellés en dur : une
     * republication qui les renomme fait échouer le cas.
     */
    @Test
    fun `une fiche livree se lit dans les deux langues, avec les memes teneurs`() {
        val francais = livree(CODE_SANS_TITRE)
        val anglais = livree(CODE_SANS_TITRE, ContentLanguage.ENGLISH)

        checkNotNull(francais) { "le code $CODE_SANS_TITRE n'est plus dans la table livree" }
        checkNotNull(anglais) { "la table livree ne porte pas l'anglais : l'import a-t-il tourne ?" }
        assertEquals("Carotte, crue", francais.name)
        assertEquals("Carrot, raw", anglais.name)
        assertEquals("les teneurs ne dependent d aucune langue", francais.kcal100, anglais.kcal100)
        assertEquals("ni le rayon", francais.category, anglais.category)
    }

    /** Le rayon suit la langue. */
    @Test
    fun `le rayon d une fiche livree suit la langue`() {
        assertEquals("légumes", livree(CODE_SANS_TITRE)?.groupName)
        assertEquals("vegetables", livree(CODE_SANS_TITRE, ContentLanguage.ENGLISH)?.groupName)
    }

    /** Les portions suivent la langue et gardent leur poids. */
    @Test
    fun `une portion livree se lit dans les deux langues, pour un meme poids`() {
        val ciqual = CiqualDatabase(ApplicationProvider.getApplicationContext())
        val francaises = ciqual.servings(CODE_AVEC_PORTION, ContentLanguage.FRENCH.tag)
        val anglaises = ciqual.servings(CODE_AVEC_PORTION, ContentLanguage.ENGLISH.tag)

        assertEquals("1 pomme moyenne", francaises.single().label)
        assertEquals("1 medium apple", anglaises.single().label)
        assertEquals(francaises.single().grams, anglaises.single().grams, 0.0)
    }

    /** La fiche générique (« pain ») reste dans la borne de l'IA (20) et de l'écran (30). */
    @Test
    fun `un mot courant garde sa fiche generique dans la borne`() {
        assertTrue("pain", cherche("pain", borne = RESOLVEUR).any { it.sourceRef == CODE_PAIN })
        assertTrue("fromage", cherche("fromage", borne = RESOLVEUR).any { it.sourceRef == CODE_FROMAGE })
        assertTrue("lait", cherche("lait", borne = RESOLVEUR).any { it.sourceRef == CODE_LAIT_DEMI_ECREME })
        assertTrue("sucre", cherche("sucre", borne = RESOLVEUR).any { it.sourceRef == CODE_SUCRE_BLANC })
        assertTrue(
            "bread",
            cherche("bread", borne = ECRAN, langue = ContentLanguage.ENGLISH).any { it.sourceRef == CODE_PAIN },
        )
        assertTrue(
            "cheese",
            cherche("cheese", borne = ECRAN, langue = ContentLanguage.ENGLISH).any { it.sourceRef == CODE_FROMAGE },
        )
    }

    /**
     * Les premières lignes d'une recherche bornée sont celles de la recherche complète,
     * même sur un préfixe de deux lettres.
     */
    @Test
    fun `la borne coupe apres le classement`() {
        listOf("pain", "lait", "de", "po").forEach { requete ->
            val complete = cherche(requete, borne = Int.MAX_VALUE)
            assertEquals(
                "les six premiers de « $requete »",
                complete.take(OUTIL).map { it.sourceRef },
                cherche(requete, borne = OUTIL).map { it.sourceRef },
            )
        }
    }

    // --- Les noms courants ----------------------------------------------

    /** Un nom courant rend en premier la forme qu'on mange (riz cuit, café prêt à boire…). */
    @Test
    fun `un nom courant rend la forme qu on mange en premier`() {
        FORMES_QU_ON_MANGE.forEach { (requete, langue, code) ->
            assertEquals("« $requete »", code, cherche(requete, borne = ECRAN, langue = langue).first().sourceRef)
        }
    }

    /** Le résolveur remplit ces lignes sans relecture. */
    @Test
    fun `le resolveur remplit la forme qu on mange`() {
        FORMES_QU_ON_MANGE.forEach { (requete, langue, code) ->
            val rendu = runBlocking { resolveur(langue)(requete) }

            assertEquals("« $requete »", MatchVerdict.AUTOMATIC, rendu.verdict)
            assertEquals("« $requete »", code, rendu.food?.sourceRef)
        }
    }

    /** L'index connaît les noms courants, même absents du libellé. */
    @Test
    fun `un nom courant trouve une fiche dont le libelle ne le dit pas`() {
        val francais = cherche("café noir", borne = ECRAN)
        val anglais = cherche("black coffee", borne = ECRAN, langue = ContentLanguage.ENGLISH)

        assertEquals(CODE_CAFE, francais.first().sourceRef)
        assertEquals(CODE_CAFE, anglais.first().sourceRef)
    }

    /** Une fiche copiée garde ses noms courants. */
    @Test
    fun `une fiche deja copiee garde ses noms courants`() {
        val copie = checkNotNull(livree(CODE_RIZ_CUIT)).toDomain(FoodId("copie"), emptyList())

        val premier = cherche("riz", borne = ECRAN, stored = listOf(copie)).first()

        assertEquals("la copie, et non une ligne provisoire", FoodId("copie"), premier.id)
        assertTrue(premier.commonNames.contains("riz"))
    }

    /** Les noms courants lus dans la base, normalisés, et seulement pour leur langue. */
    @Test
    fun `les noms courants du fichier livre remontent jusqu au modele`() {
        assertEquals(setOf("riz", "riz blanc"), livree(CODE_RIZ_CUIT)?.commonNames)
        assertEquals(setOf("rice", "white rice"), livree(CODE_RIZ_CUIT, ContentLanguage.ENGLISH)?.commonNames)
        assertEquals("sans nom courant, aucun", emptySet<String>(), livree(CODE_SANS_TITRE)?.commonNames)
    }

    private fun resolveur(langue: ContentLanguage) = ResolveFoodLabel(catalogueLivre(langue), FixedLanguage(langue))

    /** La recherche sur la table livrée, catalogue local vide. */
    private fun cherche(
        requete: String,
        borne: Int,
        langue: ContentLanguage = ContentLanguage.FRENCH,
        stored: List<Food> = emptyList(),
    ): List<Food> {
        val catalogue = catalogueLivre(langue)
        return runBlocking {
            stored.forEach { catalogue.save(it) }
            catalogue.search(requete, FoodFilter.NONE, borne).first()
        }
    }

    /** Le catalogue d'une installation neuve : Room vide, et la table livrée. */
    private fun catalogueLivre(langue: ContentLanguage): RoomFoodCatalog {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val base = Room
            .inMemoryDatabaseBuilder(context, HexavoreDatabase::class.java)
            .build()
            .also(bases::add)
        return RoomFoodCatalog(
            dao = base.foodDao(),
            marks = base.foodMarksDao(),
            ciqual = CiqualDatabase(context),
            languages = FixedLanguage(langue),
            ids = SequentialIdGenerator("provisoire"),
            clock = FixedClock(MAINTENANT),
            dispatchers = TestDispatchers(Dispatchers.IO),
        )
    }

    private companion object {
        val MAINTENANT: Instant = Instant.parse("2026-08-10T10:00:00Z")

        /** La borne du résolveur de l'IA (`ResolveFoodLabel`). */
        const val RESOLVEUR = 20

        /** La borne de l'écran de recherche. */
        const val ECRAN = 30

        /** La borne de l'outil de l'analyse approfondie (`TOOL_CANDIDATES`). */
        const val OUTIL = 6

        /** « Pain (aliment moyen) », « Bread (average) ». */
        const val CODE_PAIN = "7000"

        /** « Fromage (aliment moyen) », « Cheese (average) ». */
        const val CODE_FROMAGE = "12999"

        /** « Lait demi-écrémé, UHT ». */
        const val CODE_LAIT_DEMI_ECREME = "19041"

        /** « Sucre blanc ». */
        const val CODE_SUCRE_BLANC = "31016"

        /** « Pomme, chair et peau, crue » : une portion nommée, écrite à la main. */
        const val CODE_AVEC_PORTION = "13039"

        /** « Câpres, au vinaigre » : sans énergie déterminée, complétée à la main. */
        const val CODE_COMPLETE = "11040"

        /** « Eau de vie type calvados » : ni énergie ni alcool publiés par l'ANSES. */
        const val CODE_CALVADOS = "1024"

        /** « Pastis, prêt à boire (1 + 5) » : même trou, sur une boisson allongée. */
        const val CODE_PASTIS_ALLONGE = "1010"

        /** « Poulet, cuisse, viande rôtie/cuite au four », l'une des six lignes écrites à la main. */
        const val CODE_AVEC_TITRE = "36006"

        /** « Carotte, crue » : treize caractères, il n'y a rien à raccourcir. */
        const val CODE_SANS_TITRE = "20009"

        /** « Riz blanc, cuit, sans sel ajouté » : « riz » et « riz blanc », « rice » et « white rice ». */
        const val CODE_RIZ_CUIT = "9104"

        /** « Café, non instantané, sans sucres ajoutés, prêt à boire » : « café », « café noir ». */
        const val CODE_CAFE = "18004"

        /** Les mots simples et la fiche que chacun doit rendre en premier. */
        val FORMES_QU_ON_MANGE = listOf(
            Triple("riz", ContentLanguage.FRENCH, CODE_RIZ_CUIT),
            Triple("café", ContentLanguage.FRENCH, CODE_CAFE),
            Triple("lait", ContentLanguage.FRENCH, CODE_LAIT_DEMI_ECREME),
            Triple("avocat", ContentLanguage.FRENCH, "13004"),
            Triple("chicken", ContentLanguage.ENGLISH, "36018"),
            Triple("salmon", ContentLanguage.ENGLISH, "25996"),
        )
    }
}

/** Une version embarquée par Robolectric : ces tests portent sur SQLite, pas sur une API. */
internal const val ROBOLECTRIC_SDK = 33
