package app.hexavore.feature.home

import androidx.compose.ui.unit.dp
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.LocalDate

/** La semaine calendaire du bandeau, et les jours qu'il n'ouvre pas. */
class CalendarUiStateTest {
    @Test
    fun `la semaine commence au premier jour donne`() {
        // Deux locales : sur une machine francaise, un « lundi » en dur passerait.
        assertEquals(DayOfWeek.MONDAY, semaine(DayOfWeek.MONDAY).first().dayOfWeek)
        assertEquals(DayOfWeek.SUNDAY, semaine(DayOfWeek.SUNDAY).first().dayOfWeek)
    }

    @Test
    fun `aujourd hui reste dans la semaine, quel que soit le premier jour`() {
        assertTrue(MERCREDI in semaine(DayOfWeek.MONDAY))
        assertTrue(MERCREDI in semaine(DayOfWeek.SUNDAY))
        assertTrue(MERCREDI in semaine(DayOfWeek.SATURDAY))
    }

    @Test
    fun `la semaine d un premier jour dominical commence la veille du lundi`() {
        // Semaine commencant dimanche.
        assertEquals(MERCREDI.minusDays(3), semaine(DayOfWeek.SUNDAY).first())
    }

    @Test
    fun `la semaine porte sept jours consecutifs`() {
        val semaine = semaine(DayOfWeek.MONDAY)

        assertEquals(7, semaine.size)
        assertEquals(semaine.first().plusDays(6), semaine.last())
    }

    @Test
    fun `aujourd hui est dans la semaine, et pas forcement a la fin`() {
        // C'est tout le changement : un mercredi, aujourd'hui est au milieu.
        val semaine = semaine(DayOfWeek.MONDAY)

        assertTrue(MERCREDI in semaine)
        assertTrue(semaine.last().isAfter(MERCREDI), "la semaine continue apres aujourd'hui")
    }

    @Test
    fun `la semaine ne bouge pas d un jour a l autre`() {
        // Sept cases aux memes dates toute la semaine.
        val lundi = CalendarUiState(today = MERCREDI.with(DayOfWeek.MONDAY), firstDayOfWeek = DayOfWeek.MONDAY).week
        val jeudi = CalendarUiState(today = MERCREDI.with(DayOfWeek.THURSDAY), firstDayOfWeek = DayOfWeek.MONDAY).week

        assertEquals(lundi, jeudi)
    }

    @Test
    fun `un jour a venir est reconnu comme tel`() {
        val etat = CalendarUiState(today = MERCREDI)

        assertTrue(etat.isFuture(MERCREDI.plusDays(1)))
        assertFalse(etat.isFuture(MERCREDI), "aujourd'hui n'est pas a venir")
        assertFalse(etat.isFuture(MERCREDI.minusDays(1)))
    }

    // --- La taille des pastilles ------------------------------------------------

    @Test
    fun `sept cellules font exactement la largeur`() {
        // Sept cellules font exactement la largeur. L'egalite : trop petit gaspille, trop
        // grand deborde.
        LARGEURS.forEach { largeur ->
            assertEquals(largeur.value, (cellFootprint(largeur) * JOURS).value, EPSILON, "sur $largeur")
        }
    }

    @Test
    fun `l anneau tient dans la place de sa cellule`() {
        // L'anneau tient dans sa cellule.
        LARGEURS.forEach { largeur ->
            val place = cellFootprint(largeur)

            assertTrue(ringDiameter(place) <= place, "sur $largeur, un anneau de ${ringDiameter(place)} dans $place")
        }
    }

    @Test
    fun `l anneau laisse ses deux marges`() {
        val place = cellFootprint(360.dp)

        assertEquals(place - CellPadding * 2, ringDiameter(place))
    }

    @Test
    fun `la pastille grandit avec la largeur, jusqu a une borne`() {
        assertTrue(
            ringDiameter(cellFootprint(360.dp)) > ringDiameter(cellFootprint(320.dp)),
            "un ecran plus large donne des pastilles plus grandes",
        )
        assertEquals(
            MaxCellDiameter,
            ringDiameter(cellFootprint(1200.dp)),
            "une tablette ne montre pas sept medaillons",
        )
    }

    @Test
    fun `une cellule de tablette ne prend pas la hauteur de l ecran`() {
        // La hauteur est bornee, telephone couche.
        val place = cellFootprint(914.dp)

        assertEquals(MaxCellHeight, cellHeight(place))
        assertTrue(
            cellHeight(place) >= ringDiameter(place) + CellPadding * 2,
            "le disque doit encore entourer l'anneau",
        )
    }

    @Test
    fun `une cellule de telephone reste carree`() {
        // Debout, la cellule reste carree.
        listOf(320.dp, 360.dp, 411.dp).forEach { largeur ->
            val place = cellFootprint(largeur)

            assertEquals(place, cellHeight(place), "sur $largeur")
        }
    }

    @Test
    fun `la pastille ne descend jamais sous sa taille minimale`() {
        // Le plancher du diametre.
        assertEquals(MinCellDiameter, ringDiameter(cellFootprint(240.dp)))
    }

    private fun semaine(first: DayOfWeek) = CalendarUiState(today = MERCREDI, firstDayOfWeek = first).week

    private companion object {
        /** Un mercredi : au milieu de sa semaine, donc des jours avant et après. */
        val MERCREDI: LocalDate = LocalDate.of(2026, 8, 19)

        /** Du plus étroit qui existe encore à la tablette, en passant par les téléphones courants. */
        val LARGEURS = listOf(120.dp, 240.dp, 280.dp, 320.dp, 360.dp, 412.dp, 600.dp)

        const val JOURS = 7

        /** `Dp` est un flottant : `120 / 7 × 7` ne retombe pas toujours sur 120. */
        const val EPSILON = 0.01f
    }
}
