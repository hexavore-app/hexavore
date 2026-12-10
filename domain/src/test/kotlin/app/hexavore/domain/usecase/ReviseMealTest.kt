package app.hexavore.domain.usecase

import app.hexavore.core.testing.FixedClock
import app.hexavore.core.testing.InMemoryFoodCatalog
import app.hexavore.core.testing.InMemorySelectedDay
import app.hexavore.core.testing.SequentialIdGenerator
import app.hexavore.domain.ai.AiError
import app.hexavore.domain.ai.EstimatedUnit
import app.hexavore.domain.ai.EstimationOutcome
import app.hexavore.domain.ai.FoodRecognizer
import app.hexavore.domain.ai.Recognition
import app.hexavore.domain.ai.RecognitionInput
import app.hexavore.domain.ai.RecognitionOutcome
import app.hexavore.domain.ai.RecognizedItem
import app.hexavore.domain.diary.DraftLine
import app.hexavore.domain.diary.DraftLineId
import app.hexavore.domain.diary.EntryDraft
import app.hexavore.domain.diary.EntrySource
import app.hexavore.domain.diary.MealMoment
import app.hexavore.domain.diary.Suggestion
import app.hexavore.domain.resolution.MatchVerdict
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

/**
 * La reprise : le même repas renvoyé, seulement les lignes du modèle, la précision, et des
 * lignes déjà résolues en retour.
 */
internal class ReviseMealTest {
    private val envoyes = mutableListOf<RecognitionInput>()
    private val reponses = ArrayDeque<RecognitionOutcome>()

    private val reprise = ReviseMeal(
        recognizer = FoodRecognizer { input ->
            envoyes += input
            reponses.removeFirst()
        },
        resolve = ResolveRecognition(
            resolve = ResolveFoodLabel(InMemoryFoodCatalog(), FRANCAIS),
            create = CreateDraft(FixedClock.atNoon(JOUR), SequentialIdGenerator(), InMemorySelectedDay(JOUR)),
            estimate = { EstimationOutcome.Estimated(emptyList()) },
            languages = FRANCAIS,
        ),
    )

    @Test
    fun `une proposition sur photo renvoie la photo, sa precision et la correction`() = runTest {
        reponses += reconnu(QUINOA)

        reprise(brouillon(EntrySource.PHOTO_AI, request = "l'assiette fait 24 cm"), JPEG, "  c'etait du quinoa ")

        val envoi = envoyes.single() as RecognitionInput.Photo
        assertArrayEquals(JPEG, envoi.jpeg)
        assertEquals("l'assiette fait 24 cm", envoi.note)
        assertEquals("c'etait du quinoa", envoi.correction?.request)
    }

    @Test
    fun `une photo perdue repart des lignes et de la precision, en texte`() = runTest {
        reponses += reconnu(QUINOA)

        reprise(brouillon(EntrySource.PHOTO_AI, request = null), photo = null, request = "du quinoa")

        val envoi = envoyes.single() as RecognitionInput.Text
        assertEquals("", envoi.description)
        assertEquals("du quinoa", envoi.correction?.request)
    }

    @Test
    fun `seules les lignes du modele partent, avec leur quantite et leur unite`() = runTest {
        reponses += reconnu(QUINOA)

        reprise(brouillon(EntrySource.TEXT_AI, request = "un bol de riz"), photo = null, request = "du quinoa")

        val lignes = envoyes.single().correction?.lines.orEmpty()
        assertEquals(listOf("riz"), lignes.map { it.name })
        assertEquals(300.0, lignes.single().quantity)
        assertEquals("g", lignes.single().unit)
    }

    @Test
    fun `les lignes rendues sont resolues et marquees comme proposees`() = runTest {
        reponses += reconnu(QUINOA)

        val issue = reprise(brouillon(EntrySource.TEXT_AI, request = "un bol de riz"), null, "du quinoa")

        val lignes = (issue as RevisionOutcome.Revised).lines
        assertEquals(listOf("quinoa"), lignes.map { it.name })
        assertTrue(lignes.all { it.proposed })
    }

    @Test
    fun `un echec du modele passe tel quel`() = runTest {
        reponses += RecognitionOutcome.Failed(AiError.QuotaExceeded)

        val issue = reprise(brouillon(EntrySource.TEXT_AI, request = "un bol de riz"), null, "du quinoa")

        assertEquals(RevisionOutcome.Failed(AiError.QuotaExceeded), issue)
    }

    @Test
    fun `un fournisseur deborde est relance une fois, comme pour l analyse`() = runTest {
        reponses += RecognitionOutcome.Failed(AiError.ProviderBusy)
        reponses += reconnu(QUINOA)

        val issue = reprise(brouillon(EntrySource.TEXT_AI, request = "un bol de riz"), null, "du quinoa")

        assertEquals(2, envoyes.size)
        assertTrue(issue is RevisionOutcome.Revised)
    }

    private fun reconnu(vararg items: RecognizedItem) = RecognitionOutcome.Recognized(Recognition(items.toList()))

    /** Une ligne du modèle (avec sa suggestion) et une ligne ajoutée à la main. */
    private fun brouillon(source: EntrySource, request: String?) = EntryDraft(
        date = JOUR,
        source = source,
        lines = listOf(
            DraftLine(id = DraftLineId("l1"), name = "riz", quantity = 300.0, suggestion = SUGGESTION),
            DraftLine(id = DraftLineId("l2"), name = "pomme", quantity = 150.0),
        ),
        moment = MealMoment.LUNCH,
        request = request,
    )

    private companion object {
        val JOUR: LocalDate = LocalDate.of(2026, 12, 8)
        val QUINOA = RecognizedItem(label = "quinoa", quantity = 150.0, unit = EstimatedUnit.G, confidence = 0.8f)
        val JPEG = byteArrayOf(1, 2, 3)
        val SUGGESTION = Suggestion(
            confidence = 0.9f,
            verdict = MatchVerdict.AUTOMATIC,
            alternatives = emptyList(),
            estimated = false,
        )
    }
}
