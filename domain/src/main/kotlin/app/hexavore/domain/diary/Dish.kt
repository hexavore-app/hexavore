package app.hexavore.domain.diary

import java.time.Instant
import java.time.LocalDate

/**
 * Identifiant d'un plat : UUIDv4 généré par l'application, pour que les sauvegardes se
 * fusionnent.
 */
@JvmInline
value class DishId(val value: String)

/**
 * Un plat : plusieurs aliments, notés en une fois, rangés par ordre chronologique.
 *
 * Son nom se déduit de l'heure ([moment], [title]) sans rien demander. Sa [source] ne
 * change jamais, même après des corrections.
 */
data class Dish(
    val id: DishId,
    val date: LocalDate,
    val source: EntrySource,
    val loggedAt: Instant,
    val entries: List<FoodEntry>,
    /**
     * Le favori rejoué, s'il en vient d'un. Tombe quand le contenu est modifié ou le favori
     * supprimé ; le plat reste.
     */
    val favoriteId: FavoriteDishId? = null,
    /**
     * Le titre écrit à la main, `null` le plus souvent : le nom est alors composé par
     * [titles], sans figer de mots en base.
     */
    val title: String? = null,
    /**
     * Le moment retenu à la saisie, corrigeable (un dîner noté le lendemain matin). `null`
     * sur les plats plus anciens que les moments : leur heure fait foi.
     */
    val moment: MealMoment? = null,
)
