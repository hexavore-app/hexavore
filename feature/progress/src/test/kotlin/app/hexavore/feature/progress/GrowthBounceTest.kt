package app.hexavore.feature.progress

import app.hexavore.domain.progress.GrowthKind
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource

/** Les poses du rebond : du repos au repos, sans à-coup, chacun avec son geste. */
class GrowthBounceTest {
    @ParameterizedTest
    @EnumSource(GrowthKind::class)
    fun `le rebond part du repos et y revient`(kind: GrowthKind) {
        assertEquals(BouncePose.REST, GrowthBounce.pose(kind, 0f))
        assertEquals(BouncePose.REST, GrowthBounce.pose(kind, 1f))
        // Hors de l'intervalle, on reste au repos : un temps qui déborde ne déforme rien.
        assertEquals(BouncePose.REST, GrowthBounce.pose(kind, -0.5f))
        assertEquals(BouncePose.REST, GrowthBounce.pose(kind, 1.5f))
    }

    @ParameterizedTest
    @EnumSource(GrowthKind::class)
    fun `aucune pose ne saute d une image a la suivante`(kind: GrowthKind) {
        // Soixante images par seconde sur 640 ms : une quarantaine de pas.
        val poses = (0..40).map { GrowthBounce.pose(kind, it / 40f) }
        poses.zipWithNext().forEach { (a, b) ->
            assertTrue(kotlin.math.abs(a.scaleX - b.scaleX) < 0.05f, "$a -> $b")
            assertTrue(kotlin.math.abs(a.scaleY - b.scaleY) < 0.05f, "$a -> $b")
            assertTrue(kotlin.math.abs(a.rotation - b.rotation) < 2f, "$a -> $b")
        }
    }

    @Test
    fun `l arbre fait ressort, sans tourner ni briller`() {
        val poses = (0..100).map { GrowthBounce.pose(GrowthKind.PLANT, it / 100f) }
        assertTrue(poses.minOf { it.scaleY } < 0.9f, "il s'écrase")
        assertTrue(poses.maxOf { it.scaleY } > 1.05f, "il s'étire")
        assertTrue(poses.all { it.rotation == 0f && it.glint == 0f })
    }

    @Test
    fun `le cristal frissonne et brille, sans se deformer`() {
        val poses = (0..100).map { GrowthBounce.pose(GrowthKind.CRYSTAL, it / 100f) }
        assertTrue(poses.minOf { it.rotation } < -4f && poses.maxOf { it.rotation } > 3f, "il oscille des deux côtés")
        assertTrue(poses.maxOf { it.glint } == 1f, "l'étincelle atteint son plein")
        assertTrue(poses.all { it.scaleX == 1f && it.scaleY == 1f })
    }
}
