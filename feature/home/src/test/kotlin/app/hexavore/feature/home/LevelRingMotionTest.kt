package app.hexavore.feature.home

import app.hexavore.core.designsystem.component.levelFraction
import app.hexavore.domain.progress.Level
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** L'anneau qui avance : ses tronçons, sa jauge entre deux points, ses étincelles. */
class LevelRingMotionTest {
    private val seuil = Level.thresholdOf(13)

    @Test
    fun `sans gain ni mouvement, l anneau montre la progression`() {
        val anneau = RingMotion()
        val repos = Level.of(seuil + 300)

        assertEquals(0.4f, anneau.fraction(rest = 0.4f, gain = null))
        assertEquals(repos, anneau.level(repos, gain = null))
    }

    @Test
    fun `un gain en attente montre encore le niveau d avant`() {
        val anneau = RingMotion()
        val gain = PointsGain(from = seuil - 5, to = seuil + 20)

        assertEquals(12, anneau.level(Level.of(gain.to), gain).number)
        assertEquals(levelFraction(gain.from.toFloat()), anneau.fraction(rest = 0f, gain = gain))
    }

    @Test
    fun `ce qui pousse reste fane tant que la reprise attend, puis suit son mouvement`() {
        val anneau = RingMotion()

        assertEquals(0f, anneau.vigour(PointsGain(from = 10, to = 40, regrew = true)))
        assertEquals(1f, anneau.vigour(PointsGain(from = 10, to = 40)))
        assertEquals(1f, anneau.vigour(null))
    }
}
