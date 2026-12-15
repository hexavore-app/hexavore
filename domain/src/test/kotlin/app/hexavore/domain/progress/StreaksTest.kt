package app.hexavore.domain.progress

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate

/**
 * Les deux séries, et le matin où elles ne doivent pas tomber à zéro : aujourd'hui vide ne
 * casse rien. Un joker tient un jour vide.
 */
internal class StreaksTest {
    @Test
    fun `une journee en cours non notee ne casse pas la serie`() {
        val logged = setOf(LUNDI, MARDI, MERCREDI)

        // Jeudi matin : rien de note, et pourtant trois jours courent.
        assertEquals(3, loggingRun(logged, today = MERCREDI.plusDays(1)).days)
    }

    @Test
    fun `la journee en cours compte des qu elle est notee`() {
        val logged = setOf(LUNDI, MARDI, MERCREDI)

        assertEquals(3, loggingRun(logged, today = MERCREDI).days)
    }

    @Test
    fun `un jour saute casse la serie, et ce qui precede ne se rattrape pas`() {
        val logged = setOf(LUNDI, MERCREDI)

        assertEquals(1, loggingRun(logged, today = MERCREDI).days)
    }

    @Test
    fun `deux jours sans rien remettent la serie a zero`() {
        val logged = setOf(LUNDI)

        assertEquals(0, loggingRun(logged, today = LUNDI.plusDays(2)).days)
    }

    @Test
    fun `la serie se souvient d'avoir casse, meme une fois repartie`() {
        assertEquals(false, loggingRun(setOf(LUNDI, MARDI), today = MARDI).broken)
        assertEquals(true, loggingRun(setOf(LUNDI, MERCREDI), today = MERCREDI).broken)
    }

    @Test
    fun `un journal vide ne donne aucune serie`() {
        assertEquals(0, loggingRun(emptySet(), today = LUNDI).days)
    }

    // --- Jokers ------------------------------------------------------------------

    @Test
    fun `sept jours notes gagnent un joker, et quatorze un second`() {
        assertEquals(0, loggingRun(daysFrom(LUNDI, count = 6), today = LUNDI.plusDays(6)).jokers)
        assertEquals(1, loggingRun(daysFrom(LUNDI, count = 7), today = LUNDI.plusDays(7)).jokers)
        assertEquals(2, loggingRun(daysFrom(LUNDI, count = 14), today = LUNDI.plusDays(14)).jokers)
    }

    @Test
    fun `pas plus de deux jokers en reserve`() {
        assertEquals(Joker.MAX_HELD, loggingRun(daysFrom(LUNDI, count = 28), today = LUNDI.plusDays(28)).jokers)
    }

    @Test
    fun `la journee en cours notee peut gagner le joker`() {
        assertEquals(1, loggingRun(daysFrom(LUNDI, count = 7), today = LUNDI.plusDays(6)).jokers)
    }

    @Test
    fun `un joker gele un jour vide, qui tient la serie sans la faire monter`() {
        val trou = LUNDI.plusDays(7)
        val logged = daysFrom(LUNDI, count = 7) + trou.plusDays(1)

        val run = loggingRun(logged, today = trou.plusDays(2))

        assertEquals(8, run.days)
        assertEquals(0, run.jokers)
        assertEquals(setOf(trou), run.frozen)
    }

    @Test
    fun `deux jokers tiennent deux jours, le troisieme casse la serie`() {
        val logged = daysFrom(LUNDI, count = 14)
        val apres = LUNDI.plusDays(14)

        val tenue = loggingRun(logged, today = apres.plusDays(2))
        assertEquals(14, tenue.days)
        assertEquals(setOf(apres, apres.plusDays(1)), tenue.frozen)

        val cassee = loggingRun(logged, today = apres.plusDays(3))
        assertEquals(0, cassee.days)
        assertEquals(emptySet<LocalDate>(), cassee.frozen)
        assertEquals(setOf(apres, apres.plusDays(1)), cassee.saved, "sauves une fois, sauves pour le calendrier")
    }

    @Test
    fun `rattraper un jour gele rend son joker`() {
        val logged = daysFrom(LUNDI, count = 9)

        val run = loggingRun(logged, today = LUNDI.plusDays(9))

        assertEquals(9, run.days)
        assertEquals(1, run.jokers)
        assertEquals(emptySet<LocalDate>(), run.frozen)
    }

    @Test
    fun `une serie cassee repart sans joker`() {
        // Sept jours, trois jours vides (le joker en tient un), puis deux jours notes.
        val reprise = LUNDI.plusDays(10)
        val logged = daysFrom(LUNDI, count = 7) + daysFrom(reprise, count = 2)

        val run = loggingRun(logged, today = reprise.plusDays(1))

        assertEquals(2, run.days)
        assertEquals(0, run.jokers)
        assertEquals(emptySet<LocalDate>(), run.frozen)
    }

    @Test
    fun `la serie parfaite ignore le jour en cours, meme parfait`() {
        // Une journee en cours n'est pas parfaite.
        val perfect = setOf(LUNDI, MARDI, MERCREDI)

        assertEquals(2, perfectStreak(perfect, today = MERCREDI))
    }

    @Test
    fun `la serie parfaite se compte depuis la veille`() {
        val perfect = setOf(LUNDI, MARDI, MERCREDI)

        assertEquals(3, perfectStreak(perfect, today = MERCREDI.plusDays(1)))
    }

    @Test
    fun `un jour gele tient la serie parfaite sans la faire monter`() {
        val perfect = setOf(LUNDI, MERCREDI)

        assertEquals(2, perfectStreak(perfect, today = MERCREDI.plusDays(1), frozen = setOf(MARDI)))
        assertEquals(1, perfectStreak(perfect, today = MERCREDI.plusDays(1)))
    }

    private fun daysFrom(first: LocalDate, count: Int): Set<LocalDate> =
        (0 until count).map { first.plusDays(it.toLong()) }.toSet()

    private companion object {
        val LUNDI: LocalDate = LocalDate.of(2026, 9, 21)
        val MARDI: LocalDate = LUNDI.plusDays(1)
        val MERCREDI: LocalDate = LUNDI.plusDays(2)
    }
}
