package app.hexavore.data.food

import app.hexavore.core.database.ciqual.CiqualDatabase
import app.hexavore.core.database.dao.FoodDao
import app.hexavore.core.database.dao.FoodMarksDao
import app.hexavore.core.database.entity.FoodEntity
import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.food.FavoriteFoods
import app.hexavore.domain.food.Food
import app.hexavore.domain.food.FoodFilter
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.food.FoodLookup
import app.hexavore.domain.food.FoodRanking
import app.hexavore.domain.food.FoodSearch
import app.hexavore.domain.food.FoodSource
import app.hexavore.domain.food.FoodStore
import app.hexavore.domain.food.FoodUsage
import app.hexavore.domain.food.RecentFoods
import app.hexavore.domain.food.SearchText
import app.hexavore.domain.identity.IdGenerator
import app.hexavore.domain.language.ContentLanguage
import app.hexavore.domain.language.ContentLanguages
import app.hexavore.domain.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Le catalogue d'aliments, adossé aux deux bases : une classe pour six ports, que le
 * domaine sépare pour ses appelants. Le septième est [RoomBarcodeLookup]. Une seule
 * instance : l'ouverture de la base de l'ANSES recopie un asset de 1,6 Mo.
 */
@Singleton
class RoomFoodCatalog @Inject constructor(
    private val dao: FoodDao,
    private val marks: FoodMarksDao,
    private val ciqual: CiqualDatabase,
    private val languages: ContentLanguages,
    private val ids: IdGenerator,
    private val clock: Clock,
    private val dispatchers: DispatcherProvider,
) : FoodSearch,
    FoodLookup,
    RecentFoods,
    FavoriteFoods,
    FoodStore,
    FoodUsage {
    /**
     * Le catalogue local, puis la table de l'ANSES, puis un seul tri.
     *
     * Une fiche copiée remplace sa ligne de l'ANSES (elle porte usages et corrections). Le
     * catalogue local n'est pas borné ; le tri final garde [limit]. Le flux suit le
     * catalogue local, que Room invalide à chaque écriture ; la table de l'ANSES, figée,
     * est relue à chaque émission. Une qualité demandée écarte la table de l'ANSES.
     */
    override fun search(query: String, filter: FoodFilter, limit: Int): Flow<List<Food>> {
        val normalised = SearchText.normalise(query)
        if (normalised.isBlank() && filter.isEmpty) return flowOf(emptyList())

        return dao
            .observeSearch(normalised)
            // Relue a chaque emission : la langue peut changer pendant que la recherche est
            // ouverte.
            .map { rows -> ciqual.results(rows, normalised, query, filter, limit, ids, languages.current()) }
            // Les lectures de l'ANSES hors du fil principal.
            .flowOn(dispatchers.io)
    }

    override suspend fun byId(id: FoodId): Food? = withContext(dispatchers.io) {
        dao.byId(id.value)?.let { ciqual.withServingsAndAnnotations(listOf(it), languages.current()).single() }
    }

    override fun observeRecent(limit: Int): Flow<List<Food>> = marks
        .observeRecent(limit)
        .map { ciqual.withServingsAndAnnotations(it, languages.current()) }
        .flowOn(dispatchers.io)

    override fun observeFavorites(): Flow<List<Food>> = marks
        .observeFavorites()
        .map { ciqual.withServingsAndAnnotations(it, languages.current()) }
        .flowOn(dispatchers.io)

    override suspend fun setFavorite(id: FoodId, favorite: Boolean) = withContext(dispatchers.io) {
        marks.setFavorite(id.value, favorite, clock.now().toEpochMilli())
    }

    /**
     * Donne une existence durable a une fiche de l'ANSES : son identifiant provisoire ne
     * designe rien, et une entree de journal le citant serait refusee.
     */
    override suspend fun place(food: Food): Food = withContext(dispatchers.io) {
        // Par (source, source_ref), stable, et non par l'identifiant provisoire.
        val reference = food.sourceRef
        val known = when {
            reference != null -> dao.byReference(food.source.name, reference)
            else -> dao.byId(food.id.value)
        }
        // Avec ses annotations : titre court et libelle dans la langue en cours.
        known?.let {
            return@withContext ciqual.withServingsAndAnnotations(listOf(it), languages.current()).single()
        }

        dao.upsert(food.toEntity(clock.now().toEpochMilli()))
        food
    }

    override suspend fun save(food: Food): FoodId = withContext(dispatchers.io) {
        dao.upsert(food.toEntity(clock.now().toEpochMilli()))
        food.id
    }

    override suspend fun delete(id: FoodId) = withContext(dispatchers.io) { dao.delete(id.value) }

    override suspend fun remember(foods: Collection<Food>, at: Instant): Map<FoodId, FoodId> =
        withContext(dispatchers.io) {
            foods.associate { food ->
                // Une fiche connue n'est pas reecrite : une correction serait defaite.
                val stored = place(food)
                marks.markUsed(stored.id.value, at.toEpochMilli())
                food.id to stored.id
            }
        }
}

/** Les deux provenances, filtrées puis classées ensemble. */
private fun CiqualDatabase.results(
    rows: List<FoodEntity>,
    normalised: String,
    query: String,
    filter: FoodFilter,
    limit: Int,
    ids: IdGenerator,
    language: ContentLanguage,
): List<Food> {
    val local = withAnnotations(rows, language).filter(filter::matches)
    // Une qualite demandee ecarte la table de l'ANSES.
    val proposed =
        if (filter.traits.isEmpty()) notYetCopied(local, normalised, filter, limit, language) else emptyList()
    // Classer, puis couper, puis habiller, dans cet ordre.
    return FoodRanking.sort(local + proposed, query)
        .take(limit)
        .map { food -> dressed(food, ids, language) }
}

/**
 * Les lignes de l'ANSES pas encore copiées, **toutes**, pour que le classement choisisse
 * (seul le parcours d'un rayon est borné en SQL, déjà trié). Elles portent un identifiant
 * d'attente et aucune portion ; [dressed] les habille après la coupe.
 */
private fun CiqualDatabase.notYetCopied(
    local: List<Food>,
    normalised: String,
    filter: FoodFilter,
    limit: Int,
    language: ContentLanguage,
): List<Food> {
    val alreadyCopied = local.mapNotNullTo(mutableSetOf()) { it.sourceRef.takeIf { _ -> it.isFromCiqual } }
    val categories = filter.categories.mapTo(mutableSetOf()) { it.name }
    val rows = if (normalised.isBlank()) {
        browse(categories, limit, language.tag)
    } else {
        search(normalised, categories, language.tag)
    }

    return rows
        .filterNot { it.code in alreadyCopied }
        .map { row -> row.toDomain(FoodId(PENDING + row.code), servings = emptyList()) }
}

/**
 * Une ligne retenue, habillée : un identifiant provisoire régénéré à chaque appel
 * ([FoodStore.place] le rend durable), et ses portions. Une fiche du catalogue local passe
 * telle quelle.
 */
private fun CiqualDatabase.dressed(food: Food, ids: IdGenerator, language: ContentLanguage): Food =
    if (food.id.value.startsWith(PENDING)) {
        food.copy(id = FoodId(ids.next()), servings = servingsOf(food.source.name, food.sourceRef, language))
    } else {
        food
    }

/**
 * Le préfixe d'un identifiant d'attente, remplacé par [dressed] avant de sortir de ce
 * fichier.
 */
private const val PENDING = "ciqual-en-attente:"

/**
 * Le rayon et le titre court des fiches copiées, relus dans la table de l'ANSES (propriétés
 * de la référence), en un seul lot.
 */
private fun CiqualDatabase.withAnnotations(rows: List<FoodEntity>, language: ContentLanguage): List<Food> {
    val annotations = annotationsOf(rows.mapNotNull { it.ciqualCode }, language.tag)
    return rows.map { it.toDomain(annotations = annotations[it.ciqualCode]) }
}

/** Comme [withAnnotations], plus les portions — pour les listes courtes qui les affichent. */
private fun CiqualDatabase.withServingsAndAnnotations(rows: List<FoodEntity>, language: ContentLanguage): List<Food> {
    val annotations = annotationsOf(rows.mapNotNull { it.ciqualCode }, language.tag)
    return rows.map {
        it.toDomain(
            servings = servingsOf(it.source, it.sourceRef, language),
            annotations = annotations[it.ciqualCode],
        )
    }
}

/** Le code de l'ANSES d'une fiche, quand elle en vient. Lui seul désigne un rayon. */
private val FoodEntity.ciqualCode: String? get() = sourceRef.takeIf { source == FoodSource.CIQUAL.name }

/** Les portions d'une fiche venue de l'ANSES. */
private fun CiqualDatabase.servingsOf(source: String, reference: String?, language: ContentLanguage) =
    if (source == FoodSource.CIQUAL.name && reference != null) {
        servings(reference, language.tag).map { it.toDomain() }
    } else {
        emptyList()
    }

private val Food.isFromCiqual: Boolean get() = source == FoodSource.CIQUAL
