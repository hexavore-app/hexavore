package app.hexavore.feature.entry

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Les lignes de l'IA arrivent l'une après l'autre, sur une horloge commune. */
class LineArrivalTest {
    @Test
    fun `l arrivee dure la premiere ligne plus un decalage par ligne suivante`() {
        assertEquals(360 + 2 * 140, LineArrivalTiming.total(count = 3, arrival = 360, stagger = 140))
        assertEquals(360, LineArrivalTiming.total(count = 0, arrival = 360, stagger = 140))
    }

    @Test
    fun `une ligne attend son tour, puis arrive`() {
        assertEquals(0f, LineArrivalTiming.progress(elapsed = 100f, index = 1, arrival = 360, stagger = 140))
        assertEquals(0.5f, LineArrivalTiming.progress(elapsed = 320f, index = 1, arrival = 360, stagger = 140))
        assertEquals(1f, LineArrivalTiming.progress(elapsed = 1000f, index = 1, arrival = 360, stagger = 140))
    }

    @Test
    fun `sans animation, tout est deja la`() {
        assertEquals(1f, LineArrivalTiming.progress(elapsed = 0f, index = 4, arrival = 0, stagger = 0))
    }
}
