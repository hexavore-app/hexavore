package app.hexavore.domain.usecase

import app.hexavore.domain.diary.DraftLine
import app.hexavore.domain.diary.DraftLineId
import app.hexavore.domain.diary.EntryDraft
import app.hexavore.domain.diary.EntrySource
import app.hexavore.domain.diary.MealMoment
import app.hexavore.domain.diary.SelectedDay
import app.hexavore.domain.food.Food
import app.hexavore.domain.identity.IdGenerator
import app.hexavore.domain.time.Clock
import java.time.LocalDate

/**
 * Fabrique un brouillon vierge et ses lignes, avec l'horloge et le générateur
 * d'identifiants.
 */
class CreateDraft(private val clock: Clock, private val ids: IdGenerator, private val selected: SelectedDay) {
    /**
     * Le jour du brouillon : celui qu'on regarde, sinon aujourd'hui. C'est ce qui permet de
     * rattraper un repas oublié.
     */
    private fun date(): LocalDate = selected.current() ?: clock.today()

    /**
     * Le moment de l'heure qu'il est (un jour passé n'a pas d'heure ; les pastilles le
     * corrigent).
     *
     * `atZone(...).toLocalTime()` et non `LocalTime.ofInstant(...)`, absent avant l'API 31
     * (`NoSuchMethodError` sous Android 11).
     */
    private fun moment(): MealMoment = MealMoment.at(clock.now().atZone(clock.zone()).toLocalTime())

    /** Un brouillon d'une seule ligne vide, daté du jour regardé. */
    operator fun invoke(source: EntrySource): EntryDraft = EntryDraft(
        date = date(),
        source = source,
        lines = listOf(line()),
        moment = moment(),
    )

    /** Un brouillon d'une ligne, préremplie depuis une fiche. */
    operator fun invoke(source: EntrySource, food: Food): EntryDraft = EntryDraft(
        date = date(),
        source = source,
        lines = listOf(DraftLine.of(DraftLineId(ids.next()), food)),
        moment = moment(),
    )

    /**
     * Un brouillon de plusieurs lignes, issu d'une reconnaissance. Une liste vide donne
     * quand même une ligne : l'écran de validation n'a pas d'état vide.
     */
    operator fun invoke(source: EntrySource, lines: List<DraftLine>): EntryDraft = EntryDraft(
        date = date(),
        source = source,
        lines = lines.ifEmpty { listOf(line()) },
        moment = moment(),
    )

    /** Une ligne vierge de plus. Sert de repli quand aucune fiche n'est disponible. */
    fun line(): DraftLine = DraftLine.blank(DraftLineId(ids.next()))

    /** Une ligne de plus, préremplie depuis une fiche — ce que produit « Ajouter un aliment ». */
    fun line(food: Food): DraftLine = DraftLine.of(DraftLineId(ids.next()), food)
}
