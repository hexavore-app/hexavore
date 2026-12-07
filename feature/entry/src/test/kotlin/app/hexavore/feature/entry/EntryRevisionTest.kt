package app.hexavore.feature.entry

import app.hexavore.domain.ai.AiError
import app.hexavore.domain.ai.Recognition
import app.hexavore.domain.ai.RecognitionInput
import app.hexavore.domain.ai.RecognitionOutcome
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * La reprise d'une proposition par l'IA : seules les lignes du modèle changent, et l'on peut
 * revenir en arrière, même après la mort du processus.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class EntryRevisionTest : EntryViewModelFixture() {
    @Test
    fun `la reprise remplace les lignes du modele et garde celles ajoutees a la main`() = runTest(dispatcher) {
        runBlocking { catalogue.save(POMME) }
        deposer(item("riz", 300.0), phrase = "un bol de riz")
        val viewModel = viewModel(proposal = true)
        viewModel.content()
        ajouterAliment(viewModel, POMME)
        reponse = RecognitionOutcome.Recognized(Recognition(listOf(item("riz complet", 150.0))))

        viewModel.revision.ask()
        viewModel.revision.revise("du riz complet, 150 g")

        val state = viewModel.content()
        assertEquals(listOf("riz complet", POMME.name), state.form.lines.map { it.name })
        assertEquals(RevisionPhase.Idle, state.revision)
        assertTrue(state.revisionUndoable)
        // Le modele revoit la meme phrase, et seulement ses propres lignes.
        val envoi = envoyes.single() as RecognitionInput.Text
        assertEquals("un bol de riz", envoi.description)
        assertEquals(listOf("riz"), envoi.correction?.lines?.map { it.name })
        assertEquals("du riz complet, 150 g", envoi.correction?.request)
    }

    @Test
    fun `annuler la reprise rend les lignes d avant`() = runTest(dispatcher) {
        deposer(item("riz", 300.0))
        val viewModel = viewModel(proposal = true)
        val avant = viewModel.content().form.lines
        reponse = RecognitionOutcome.Recognized(Recognition(listOf(item("quinoa", 150.0))))
        viewModel.revision.revise("c'etait du quinoa")

        viewModel.revision.undo()

        val state = viewModel.content()
        assertEquals(avant, state.form.lines)
        assertFalse(state.revisionUndoable)
    }

    @Test
    fun `une reprise ratee ne touche pas au formulaire et dit pourquoi`() = runTest(dispatcher) {
        deposer(item("riz", 300.0))
        val viewModel = viewModel(proposal = true)
        val avant = viewModel.content().form
        reponse = RecognitionOutcome.Failed(AiError.QuotaExceeded)

        viewModel.revision.revise("c'etait du quinoa")

        val state = viewModel.content()
        assertEquals(avant, state.form)
        assertEquals(RevisionPhase.Failed(AiError.QuotaExceeded), state.revision)
        assertFalse(state.revisionUndoable)
    }

    @Test
    fun `une precision vide n envoie rien`() = runTest(dispatcher) {
        deposer(item("riz", 300.0))
        val viewModel = viewModel(proposal = true)
        viewModel.content()

        viewModel.revision.revise("   ")

        assertTrue(envoyes.isEmpty())
    }

    @Test
    fun `l annulation d une reprise survit a la mort du processus`() = runTest(dispatcher) {
        deposer(item("riz", 300.0))
        val handle = route(proposal = true)
        val premier = viewModel(handle = handle)
        val avant = premier.content().form.lines
        reponse = RecognitionOutcome.Recognized(Recognition(listOf(item("quinoa", 150.0))))
        premier.revision.revise("c'etait du quinoa")
        premier.content()

        val recree = viewModel(handle = handle)
        assertTrue(recree.content().revisionUndoable)
        recree.revision.undo()

        assertEquals(avant.map { it.name }, recree.content().form.lines.map { it.name })
    }
}
