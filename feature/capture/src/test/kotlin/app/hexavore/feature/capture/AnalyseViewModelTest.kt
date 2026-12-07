package app.hexavore.feature.capture

import androidx.lifecycle.SavedStateHandle
import app.hexavore.core.designsystem.component.SlowAnalysis
import app.hexavore.core.testing.InMemoryDishPhotos
import app.hexavore.core.testing.InMemoryPhotoSettings
import app.hexavore.core.testing.resolutionForTests
import app.hexavore.domain.ai.AiConfiguration
import app.hexavore.domain.ai.AiError
import app.hexavore.domain.ai.AiProvider
import app.hexavore.domain.ai.AiSettings
import app.hexavore.domain.ai.ApiKey
import app.hexavore.domain.ai.EstimatedUnit
import app.hexavore.domain.ai.EstimationOutcome
import app.hexavore.domain.ai.FoodRecognizer
import app.hexavore.domain.ai.InMemoryPendingProposal
import app.hexavore.domain.ai.NutritionEstimator
import app.hexavore.domain.ai.PhotoConsent
import app.hexavore.domain.ai.Recognition
import app.hexavore.domain.ai.RecognitionInput
import app.hexavore.domain.ai.RecognitionOutcome
import app.hexavore.domain.ai.RecognizedItem
import app.hexavore.domain.ai.SLOW_ANALYSIS_MILLIS
import app.hexavore.domain.diary.EntrySource
import app.hexavore.domain.usecase.AnalyseMeal
import app.hexavore.domain.usecase.StageDishPhoto
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/**
 * L'écran d'IA sans appareil : consentement, annulation, ce qui part et ce qui survit à un
 * échec.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class AnalyseViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val pending = InMemoryPendingProposal()
    private val consent = RecordingConsent()
    private val sent = mutableListOf<RecognitionInput>()
    private var outcome: RecognitionOutcome = RecognitionOutcome.Recognized(Recognition(listOf(RIZ)))

    private val recognizer = FoodRecognizer { input ->
        sent += input
        outcome
    }

    // Le depot des photos et son reglage, allume.
    private val photos = InMemoryDishPhotos()
    private val keeping = InMemoryPhotoSettings()
    private val stagePhoto = StageDishPhoto(photos, keeping)

    @BeforeEach
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    // --- Ce qui part ------------------------------------------------------------

    @Test
    fun `sans photo, c est la phrase qui part`() = runTest {
        val viewModel = viewModel()
        viewModel.onText("  un bol de riz et deux oeufs  ")

        viewModel.onAnalyse()
        advanceUntilIdle()

        assertEquals(RecognitionInput.Text("un bol de riz et deux oeufs"), sent.single())
        assertEquals(EntrySource.TEXT_AI, pending.take()?.source)
    }

    @Test
    fun `avec photo, la phrase devient la precision`() = runTest {
        // Le texte precise la photo.
        consent.given = true
        val viewModel = viewModel()
        viewModel.onPhoto(JPEG)
        viewModel.onText("  l assiette fait 24 cm  ")

        viewModel.onAnalyse()
        advanceUntilIdle()

        val photo = sent.single() as RecognitionInput.Photo
        assertEquals("l assiette fait 24 cm", photo.note)
        assertEquals(EntrySource.PHOTO_AI, pending.take()?.source)
    }

    @Test
    fun `une precision vide n est pas une precision`() = runTest {
        // Pas de precision vide.
        consent.given = true
        val viewModel = viewModel()
        viewModel.onPhoto(JPEG)
        viewModel.onText("   ")

        viewModel.onAnalyse()
        advanceUntilIdle()

        assertNull((sent.single() as RecognitionInput.Photo).note)
    }

    @Test
    fun `sans photo ni phrase, rien ne part`() = runTest {
        consent.given = true
        val viewModel = viewModel()

        viewModel.onAnalyse()
        advanceUntilIdle()

        assertEquals(emptyList<RecognitionInput>(), sent)
    }

    @Test
    fun `retirer la photo rend la main au texte`() = runTest {
        // Une photo mal cadree qu'on remplace par une phrase, sans quitter l'ecran.
        consent.given = true
        val viewModel = viewModel()
        viewModel.onPhoto(JPEG)
        viewModel.onText("un bol de riz")

        viewModel.onRemovePhoto()
        viewModel.onAnalyse()
        advanceUntilIdle()

        assertEquals(RecognitionInput.Text("un bol de riz"), sent.single())
        assertEquals(EntrySource.TEXT_AI, pending.take()?.source)
    }

    // --- Le consentement --------------------------------------------------------

    @Test
    fun `rien ne part avant que l avertissement soit accepte`() = runTest {
        // L'accord avant tout envoi de photo.
        val viewModel = viewModel()
        viewModel.onPhoto(JPEG)

        viewModel.onAnalyse()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.consentNeeded)
        assertEquals(emptyList<RecognitionInput>(), sent)
        assertNull(pending.take())
    }

    @Test
    fun `une phrase part sans avertissement`() = runTest {
        // Une phrase part sans accord.
        val viewModel = viewModel()
        viewModel.onText("un bol de riz")

        viewModel.onAnalyse()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.consentNeeded)
        assertEquals(1, sent.size)
        assertFalse(consent.given, "rien n'a ete accepte, donc rien n'a ete enregistre")
    }

    @Test
    fun `l avertissement nomme le fournisseur`() = runTest {
        // Le fournisseur est nomme.
        val viewModel = viewModel()
        viewModel.onPhoto(JPEG)

        viewModel.onAnalyse()
        advanceUntilIdle()

        assertEquals("Anthropic", viewModel.uiState.value.provider)
    }

    @Test
    fun `accepter enregistre l accord et envoie dans la foulee`() = runTest {
        val viewModel = viewModel()
        viewModel.onPhoto(JPEG)
        viewModel.onAnalyse()
        advanceUntilIdle()

        viewModel.onConsent()
        advanceUntilIdle()

        assertTrue(consent.given, "l accord doit survivre a la fermeture de l ecran")
        assertTrue(viewModel.uiState.value.analysed)
        assertEquals(EntrySource.PHOTO_AI, pending.take()?.source)
    }

    @Test
    fun `un accord deja donne ne se redemande pas`() = runTest {
        consent.given = true
        val viewModel = viewModel()
        viewModel.onPhoto(JPEG)

        viewModel.onAnalyse()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.consentNeeded, "un avertissement repete n est plus lu")
        assertEquals(1, sent.size)
    }

    @Test
    fun `refuser garde la photo et n envoie rien`() = runTest {
        val viewModel = viewModel()
        viewModel.onPhoto(JPEG)
        viewModel.onAnalyse()
        advanceUntilIdle()

        viewModel.onConsentDeclined()

        assertFalse(viewModel.uiState.value.consentNeeded)
        assertEquals(emptyList<RecognitionInput>(), sent)
        assertTrue(viewModel.uiState.value.photo != null, "changer d avis ne doit pas reprendre la photo")
    }

    // --- Les échecs -------------------------------------------------------------

    @Test
    fun `un echec garde la photo et la phrase`() = runTest {
        // La saisie survit a l'echec.
        consent.given = true
        outcome = RecognitionOutcome.Failed(AiError.NoNetwork)
        val viewModel = viewModel()
        viewModel.onPhoto(JPEG)
        viewModel.onText("l assiette fait 24 cm")

        viewModel.onAnalyse()
        advanceUntilIdle()

        assertEquals(AiError.NoNetwork, viewModel.uiState.value.error)
        assertTrue(viewModel.uiState.value.photo != null)
        assertEquals("l assiette fait 24 cm", viewModel.uiState.value.text)
        assertNull(pending.take(), "un echec ne depose rien")
    }

    @Test
    fun `une nouvelle photo efface l echec de la precedente`() = runTest {
        consent.given = true
        outcome = RecognitionOutcome.Failed(AiError.NoNetwork)
        val viewModel = viewModel()
        viewModel.onPhoto(JPEG)
        viewModel.onAnalyse()
        advanceUntilIdle()

        viewModel.onPhoto(byteArrayOf(9, 9, 9))

        assertNull(viewModel.uiState.value.error, "ce qui s affichait ne se rapporte plus a ce qu on regarde")
    }

    @Test
    fun `relancer efface l erreur precedente`() = runTest {
        outcome = RecognitionOutcome.Failed(AiError.NoNetwork)
        val viewModel = viewModel()
        viewModel.onText("un bol de riz")
        viewModel.onAnalyse()
        advanceUntilIdle()
        outcome = RecognitionOutcome.Recognized(Recognition(listOf(RIZ)))

        viewModel.onAnalyse()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.error)
        assertTrue(viewModel.uiState.value.analysed)
    }

    @Test
    fun `un second appui pendant l analyse ne repaie pas la meme demande`() = runTest {
        // Chaque appel se paie : un double tap acheterait deux fois la meme assiette.
        val viewModel = AnalyseViewModel(
            analyseMeal = AnalyseMeal(
                recognizer = {
                    sent += it
                    awaitCancellation()
                },
                pending = pending,
                stagePhoto = stagePhoto,
                resolve = resolutionForTests(),
            ),
            consent = consent,
            settings = SETTINGS,
        )
        viewModel.onText("un bol de riz")

        viewModel.onAnalyse()
        viewModel.onAnalyse()

        assertEquals(1, sent.size)
    }

    @Test
    fun `annuler coupe l appel en vol`() = runTest {
        // Annuler coupe l'appel, pas seulement l'affichage.
        consent.given = true
        var coupe = false
        val viewModel = AnalyseViewModel(
            analyseMeal = AnalyseMeal(
                recognizer = {
                    try {
                        awaitCancellation()
                    } finally {
                        coupe = true
                    }
                },
                pending = pending,
                stagePhoto = stagePhoto,
                resolve = resolutionForTests(),
            ),
            consent = consent,
            settings = SETTINGS,
        )
        viewModel.onPhoto(JPEG)
        viewModel.onAnalyse()

        viewModel.onCancel()

        assertTrue(coupe, "la requete en vol doit etre coupee, pas seulement masquee")
        assertFalse(viewModel.uiState.value.analysing)
    }

    @Test
    fun `l estimation se dit pendant qu elle se fait, et se tait apres`() = runTest {
        // L'estimation s'attend sur cet ecran.
        val reponse = CompletableDeferred<EstimationOutcome>()
        val viewModel = estimating { reponse.await() }
        viewModel.onText("un bol de riz")
        viewModel.onAnalyse()

        assertTrue(viewModel.uiState.value.estimating, "l'attente de l'estimation doit se dire")

        reponse.complete(EstimationOutcome.Estimated(emptyList()))
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.estimating)
        assertTrue(viewModel.uiState.value.analysed)
    }

    @Test
    fun `annuler pendant l estimation remet l ecran au repos`() = runTest {
        // « Annuler » couvre l'estimation.
        val viewModel = estimating { awaitCancellation() }
        viewModel.onText("un bol de riz")
        viewModel.onAnalyse()

        viewModel.onCancel()

        assertFalse(viewModel.uiState.value.estimating)
        assertFalse(viewModel.uiState.value.analysing)
        assertNull(pending.take(), "rien n'est depose quand on renonce")
    }

    @Test
    fun `passe dix secondes, l ecran nomme le fournisseur qui fait attendre`() = runTest {
        // Le fournisseur gratuit est nomme, et la gratuite dite seulement pour lui.
        val viewModel = waiting(settings = GEMINI)
        viewModel.onText("un bol de riz")
        viewModel.onAnalyse()

        advanceTimeBy(SLOW_ANALYSIS_MILLIS + 1)

        assertEquals(SlowAnalysis(provider = "Google Gemini", free = true), viewModel.uiState.value.slow)
        assertTrue(viewModel.uiState.value.analysing, "la note n'interrompt rien")
    }

    @Test
    fun `une cle payante n entend pas parler de gratuite`() = runTest {
        val viewModel = waiting(settings = SETTINGS)
        viewModel.onText("un bol de riz")
        viewModel.onAnalyse()

        advanceTimeBy(SLOW_ANALYSIS_MILLIS + 1)

        assertEquals(SlowAnalysis(provider = "Anthropic", free = false), viewModel.uiState.value.slow)
    }

    @Test
    fun `avant dix secondes, aucune note`() = runTest {
        val viewModel = waiting(settings = GEMINI)
        viewModel.onText("un bol de riz")
        viewModel.onAnalyse()

        advanceTimeBy(SLOW_ANALYSIS_MILLIS - 1)

        assertNull(viewModel.uiState.value.slow)
    }

    @Test
    fun `la note retombe avec l attente`() = runTest {
        val viewModel = waiting(settings = GEMINI)
        viewModel.onText("un bol de riz")
        viewModel.onAnalyse()
        advanceTimeBy(SLOW_ANALYSIS_MILLIS + 1)

        viewModel.onCancel()

        assertNull(viewModel.uiState.value.slow, "une note sous un ecran qui n'attend plus mentirait")
    }

    @Test
    fun `revenir sur l ecran ne repart pas vers une validation vide`() = runTest {
        val viewModel = viewModel()
        viewModel.onText("un bol de riz")
        viewModel.onAnalyse()
        advanceUntilIdle()

        viewModel.onNavigated()

        assertFalse(viewModel.uiState.value.analysed)
    }

    // --- Décor ------------------------------------------------------------------

    private fun viewModel(handle: SavedStateHandle = SavedStateHandle()) = AnalyseViewModel(
        analyseMeal = AnalyseMeal(recognizer, pending, stagePhoto, resolutionForTests()),
        consent = consent,
        settings = SETTINGS,
        savedStateHandle = handle,
    )

    /** Un écran dont le fournisseur ne répond jamais : l'attente dure tant qu'on ne l'annule pas. */
    private fun waiting(settings: AiSettings) = AnalyseViewModel(
        analyseMeal = AnalyseMeal({ awaitCancellation() }, pending, stagePhoto, resolutionForTests()),
        consent = consent,
        settings = settings,
    )

    /** Un écran dont l'étape 4 répond quand on le décide : tout libellé y part, le catalogue est vide. */
    private fun estimating(estimate: NutritionEstimator) = AnalyseViewModel(
        analyseMeal = AnalyseMeal(recognizer, pending, stagePhoto, resolutionForTests(estimate = estimate)),
        consent = consent,
        settings = SETTINGS,
    )

    @Test
    fun `la phrase en cours survit a la mort du processus`() {
        // La phrase survit a la recreation, pas la photo.
        val handle = SavedStateHandle()
        viewModel(handle).onText("deux oeufs et une tartine")

        assertEquals("deux oeufs et une tartine", viewModel(handle).uiState.value.text)
    }

    /** Un consentement qui se souvient, sans fichier. */
    private class RecordingConsent(var given: Boolean = false) : PhotoConsent {
        override suspend fun accepted(): Boolean = given

        override suspend fun accept() {
            given = true
        }
    }

    private companion object {
        val JPEG = byteArrayOf(1, 2, 3)
        val RIZ = RecognizedItem(label = "riz", quantity = 1.0, unit = EstimatedUnit.BOWL, confidence = 0.9f)

        /** Le fournisseur gratuit : celui à qui la note parle de gratuité. */
        val GEMINI = AiSettings {
            AiConfiguration(
                provider = AiProvider.GEMINI,
                apiKey = ApiKey("cle-gemini-de-test"),
                model = "gemini-3.5-flash-lite",
                baseUrl = "https://generativelanguage.googleapis.com/",
            )
        }

        val SETTINGS = AiSettings {
            AiConfiguration(
                provider = AiProvider.ANTHROPIC,
                apiKey = ApiKey("sk-ant-de-test"),
                model = "claude-opus-5",
                baseUrl = "https://api.anthropic.com/",
            )
        }
    }
}
