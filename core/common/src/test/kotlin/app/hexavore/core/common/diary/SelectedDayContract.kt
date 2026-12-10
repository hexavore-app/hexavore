package app.hexavore.core.common.diary

import app.hexavore.core.testing.FixedClock
import app.hexavore.core.testing.InMemorySelectedDay
import app.hexavore.domain.diary.SelectedDay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate

/**
 * Ce que le vrai ([CurrentSelectedDay]) et le faux (`InMemorySelectedDay`) doivent tenir,
 * pour que le faux ne soit pas plus indulgent. Que le bouton d'ajout écrive sur ce jour est
 * le rôle de `DraftDayTest`.
 */
abstract class SelectedDayContract {
    protected abstract fun jour(): SelectedDay

    @Test
    fun `au depart, aucun jour choisi`() {
        assertNull(jour().current(), "rouvrir l'application montre aujourd'hui, et non le dernier jour visite")
    }

    @Test
    fun `un jour passe choisi se retrouve`() {
        val jour = jour()

        jour.select(MARDI)

        assertEquals(MARDI, jour.current())
    }

    @Test
    fun `choisir aujourd hui range null, et non sa date`() {
        // `null` veut dire aujourd'hui, quel que soit le jour.
        val jour = jour()

        jour.select(AUJOURD_HUI)

        assertNull(jour.current())
    }

    @Test
    fun `revenir a aujourd hui efface le jour choisi`() {
        val jour = jour()
        jour.select(MARDI)

        jour.select(null)

        assertNull(jour.current())
    }

    @Test
    fun `le flux porte la meme valeur que la lecture immediate`() = runBlocking {
        // Le flux et la lecture directe disent la meme chose.
        val jour = jour()
        jour.select(MARDI)

        assertEquals(jour.current(), jour.observe().first())
    }

    @Test
    fun `le flux emet le retour a aujourd hui`() = runBlocking {
        val jour = jour()
        jour.select(MARDI)

        jour.select(null)

        assertNull(jour.observe().first())
    }

    protected companion object {
        val AUJOURD_HUI: LocalDate = LocalDate.of(2026, 8, 23)
        val MARDI: LocalDate = LocalDate.of(2026, 8, 18)
    }
}

/** Le vrai, celui que l'application injecte. */
class CurrentSelectedDayTest : SelectedDayContract() {
    override fun jour(): SelectedDay = CurrentSelectedDay(FixedClock.atNoon(AUJOURD_HUI))
}

/** Le faux, celui contre lequel presque tous les autres tests sont écrits. */
class InMemorySelectedDayTest : SelectedDayContract() {
    override fun jour(): SelectedDay = InMemorySelectedDay(today = AUJOURD_HUI)
}
