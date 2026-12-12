package app.hexavore.feature.home

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.abs

/** Les poses du halo : il finit au repos, sans à-coup, avec ses trois gestes. */
class NewDishHaloTest {
    private val poses = (0..STEPS).map { NewDishHalo.pose(it / STEPS.toFloat()) }

    @Test
    fun `le halo finit au repos, et un temps qui deborde n y change rien`() {
        assertEquals(HaloPose.REST, NewDishHalo.pose(1f))
        assertEquals(HaloPose.REST, NewDishHalo.pose(1.5f))
        assertEquals(1f, NewDishHalo.pose(0f).beat, "l'hexagone part de sa taille")
    }

    @Test
    fun `aucune pose ne saute d une image a la suivante`() {
        poses.zipWithNext().forEach { (a, b) ->
            assertTrue(abs(a.beat - b.beat) < 0.02f, "$a -> $b")
            assertTrue(abs(a.ringScale - b.ringScale) < 0.08f, "$a -> $b")
            assertTrue(abs(a.ringAlpha - b.ringAlpha) < 0.12f, "$a -> $b")
            assertTrue(abs(a.labelAlpha - b.labelAlpha) < 0.12f, "$a -> $b")
        }
    }

    @Test
    fun `l hexagone bat une fois, puis ne bouge plus`() {
        assertTrue(poses.maxOf { it.beat } > 1.05f, "il bat")
        assertTrue(poses.all { it.beat >= 1f }, "sans jamais rétrécir")
        val late = poses.filter { it.labelAlpha > 0f && it.labelRise > 0.9f }
        assertTrue(late.all { it.beat == 1f }, "fini avant l'étiquette")
    }

    @Test
    fun `l anneau s elargit en s effacant, l etiquette monte`() {
        poses.zipWithNext().forEach { (a, b) ->
            assertTrue(b.ringScale >= a.ringScale && b.ringAlpha <= a.ringAlpha, "$a -> $b")
            assertTrue(b.labelRise >= a.labelRise, "$a -> $b")
        }
        assertTrue(poses.first().ringAlpha > 0.5f, "l'anneau part visible")
        assertTrue(poses.maxOf { it.labelAlpha } > 0.9f, "l'étiquette se lit")
    }

    private companion object {
        /** Soixante images par seconde sur 900 ms. */
        const val STEPS = 54
    }
}
