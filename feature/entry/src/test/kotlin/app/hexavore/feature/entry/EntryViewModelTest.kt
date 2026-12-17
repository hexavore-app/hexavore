package app.hexavore.feature.entry

import androidx.lifecycle.SavedStateHandle
import app.hexavore.core.testing.SampleDiary
import app.hexavore.domain.diary.DishPhotos
import app.hexavore.domain.diary.EntrySource
import app.hexavore.domain.diary.MealMoment
import app.hexavore.domain.goal.Goal
import app.hexavore.domain.goal.Goals
import app.hexavore.domain.nutrition.Macro
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
internal class EntryViewModelTest : EntryViewModelFixture() {
    @Test
    fun `une saisie neuve ouvre sur une ligne vide et non enregistrable`() = runTest(dispatcher) {
        val state = viewModel().content()

        assertEquals(1, state.form.lines.size)
        assertFalse(state.saveable, "une ligne vide n'est pas une saisie")
        assertEquals(EntrySource.MANUAL, state.form.source)
        assertEquals(jour, state.form.date, "la journee vient de l'horloge, jamais de LocalDate.now()")
    }

    @Test
    fun `l ecran accepte plusieurs lignes des le depart`() = runTest(dispatcher) {
        // Plusieurs lignes, sans rien savoir de la provenance.
        val viewModel = viewModel()

        ajouterAliment(viewModel, RIZ)
        ajouterAliment(viewModel, POULET)
        advanceUntilIdle()

        assertEquals(3, viewModel.content().form.lines.size)
    }

    @Test
    fun `un aliment choisi arrive prerempli, avec sa reference`() = runTest(dispatcher) {
        // La ligne ajoutee porte la fiche et sa reference.
        val viewModel = viewModel()

        ajouterAliment(viewModel, RIZ)
        advanceUntilIdle()

        val ajoutee = viewModel.content().form.lines.last()
        assertEquals("Riz blanc, cuit", ajoutee.name)
        assertEquals("155", ajoutee.macros[Macro.CALORIES])
        assertEquals(RIZ.per100g, ajoutee.reference)
    }

    @Test
    fun `les valeurs s affichent en grammes entiers`() = runTest(dispatcher) {
        // Arrondi a l'aller.
        val viewModel = viewModel()

        ajouterAliment(viewModel, POMME)
        advanceUntilIdle()

        val ajoutee = viewModel.content().form.lines.last()
        assertEquals("81", ajoutee.macros[Macro.CALORIES], "54 kcal pour 100 g, sur 150 g")
        assertEquals("2", ajoutee.macros[Macro.FIBER], "1,4 g pour 100 g, sur 150 g")
    }

    @Test
    fun `changer la quantite recalcule les valeurs affichees`() = runTest(dispatcher) {
        val viewModel = viewModel()
        ajouterAliment(viewModel, RIZ)
        advanceUntilIdle()
        val ligne = viewModel.content().form.lines.last().id

        viewModel.onLineEdit(ligne, LineEdit.Quantity("200"))

        assertEquals("310", viewModel.content().form.lines.last().macros[Macro.CALORIES])
    }

    @Test
    fun `une ligne complete rend la saisie enregistrable`() = runTest(dispatcher) {
        val viewModel = viewModel()
        val ligne = viewModel.content().form.lines.single().id

        viewModel.onLineEdit(ligne, LineEdit.Name("Riz"))
        viewModel.onLineEdit(ligne, LineEdit.Quantity("150"))
        viewModel.onLineEdit(ligne, LineEdit.MacroValue(Macro.CALORIES, "195"))

        assertTrue(viewModel.content().saveable)
    }

    @Test
    fun `une seule ligne incomplete suffit a bloquer l enregistrement`() = runTest(dispatcher) {
        // Une ligne incomplete ne s'enregistre pas.
        val viewModel = viewModel()
        val premiere = viewModel.content().form.lines.single().id
        remplir(viewModel, premiere)

        viewModel.onLineEdit(premiere, LineEdit.Quantity(""))

        assertFalse(viewModel.content().saveable)
    }

    @Test
    fun `enregistrer ecrit un plat avec toutes ses lignes`() = runTest(dispatcher) {
        val viewModel = viewModel()
        remplir(viewModel, viewModel.content().form.lines.single().id)
        ajouterAliment(viewModel, POULET)
        advanceUntilIdle()
        remplir(viewModel, viewModel.content().form.lines.last().id, nom = "Poulet")

        viewModel.onSave()

        assertEquals(EntryUiState.Saved, viewModel.uiState.value)
        assertEquals(listOf("Riz", "Poulet"), diary.dishes.single().entries.map { it.displayName })
    }

    @Test
    fun `comme hier rouvre le plat d'hier comme un nouveau plat, ecrit seulement a la validation`() =
        runTest(dispatcher) {
            diary.setContent(SampleDiary.day(jour.minusDays(1)))
            val viewModel = viewModel(handle = SavedStateHandle(mapOf("againDishId" to "sample-13")))

            val content = viewModel.content()
            assertEquals(3, content.form.lines.size)
            assertNull(content.form.dishId, "un nouveau plat, pas une modification")
            assertEquals(3, diary.dishes.size, "rien d'ecrit avant la validation")

            viewModel.onSave()

            assertEquals(4, diary.dishes.size)
            assertEquals(jour, diary.dishes.last().date)
        }

    @Test
    fun `sans titre ecrit, le plat s enregistre avec le moment de l heure`() = runTest(dispatcher) {
        // Le titre propose ne s'ecrit pas.
        val viewModel = viewModel()
        remplir(viewModel, viewModel.content().form.lines.single().id)

        viewModel.onSave()

        val plat = diary.dishes.single()
        assertNull(plat.title, "un titre que personne n'a tape ne s'ecrit pas")
        assertEquals(MealMoment.LUNCH, plat.moment)
    }

    @Test
    fun `un titre tape s enregistre`() = runTest(dispatcher) {
        val viewModel = viewModel()
        remplir(viewModel, viewModel.content().form.lines.single().id)

        viewModel.onTitle("Poke bowl")
        viewModel.onSave()

        assertEquals("Poke bowl", diary.dishes.single().title)
    }

    @Test
    fun `une pastille de moment efface le titre ecrit`() = runTest(dispatcher) {
        // Une pastille remplace le titre.
        val viewModel = viewModel()
        remplir(viewModel, viewModel.content().form.lines.single().id)
        viewModel.onTitle("Poke bowl")

        viewModel.onMoment(MealMoment.DINNER)
        viewModel.onSave()

        val plat = diary.dishes.single()
        assertNull(plat.title)
        assertEquals(MealMoment.DINNER, plat.moment)
    }

    @Test
    fun `la boite de nom propose le titre du plat`() = runTest(dispatcher) {
        // L'etat reste observe pendant le geste : une nouvelle collecte masquerait un nom
        // absent du `combine`.
        val viewModel = viewModel()
        remplir(viewModel, viewModel.content().form.lines.single().id)
        val observation = backgroundScope.launch { viewModel.uiState.collect { } }

        viewModel.favorite.propose("Déjeuner") { nom, rang -> "$nom $rang" }
        advanceUntilIdle()

        assertEquals("Déjeuner", (viewModel.uiState.value as EntryUiState.Content).favoriteProposal)
        observation.cancel()
    }

    @Test
    fun `un nom deja pris fait proposer le rang suivant`() = runTest(dispatcher) {
        val viewModel = viewModel()
        remplir(viewModel, viewModel.content().form.lines.single().id)
        viewModel.favorite.propose("Déjeuner") { nom, rang -> "$nom $rang" }
        advanceUntilIdle()
        viewModel.favorite.save("Déjeuner")
        advanceUntilIdle()

        val second = viewModel()
        remplir(second, second.content().form.lines.single().id)
        second.favorite.propose("Déjeuner") { nom, rang -> "$nom $rang" }
        advanceUntilIdle()

        assertEquals("Déjeuner 2", second.content().favoriteProposal)
    }

    @Test
    fun `modifier un favori enregistre, meme apres avoir touche une ligne`() = runTest(dispatcher) {
        // Modifier un favori enregistre : l'identifiant vient de la route.
        val premier = viewModel()
        remplir(premier, premier.content().form.lines.single().id)
        premier.favorite.propose("Flocons") { nom, rang -> "$nom $rang" }
        advanceUntilIdle()
        premier.favorite.save("Flocons")
        advanceUntilIdle()
        val id = favoris.all.single().id

        val editeur = viewModel(favoriteId = id.value, editingFavorite = true)
        remplir(editeur, editeur.content().form.lines.single().id, nom = "Flocons complets", kcal = "220")
        editeur.onSave()
        advanceUntilIdle()

        assertTrue(editeur.uiState.value is EntryUiState.Saved, "la modification doit aboutir")
        assertEquals("Flocons complets", favoris.all.single().components.single().name)
    }

    @Test
    fun `modifier un favori ne note aucun plat`() = runTest(dispatcher) {
        // On est venu corriger un modele, pas manger.
        val premier = viewModel()
        remplir(premier, premier.content().form.lines.single().id)
        premier.favorite.propose("Flocons") { nom, rang -> "$nom $rang" }
        advanceUntilIdle()
        premier.favorite.save("Flocons")
        advanceUntilIdle()
        val plats = diary.dishes.size

        val editeur = viewModel(favoriteId = favoris.all.single().id.value, editingFavorite = true)
        remplir(editeur, editeur.content().form.lines.single().id, kcal = "220")
        editeur.onSave()
        advanceUntilIdle()

        assertEquals(plats, diary.dishes.size)
    }

    @Test
    fun `la boite se referme quand le favori est enregistre`() = runTest(dispatcher) {
        // Sur l'ecriture aboutie et sur elle seule : c'est le seul signal fiable.
        val viewModel = viewModel()
        remplir(viewModel, viewModel.content().form.lines.single().id)
        val observation = backgroundScope.launch { viewModel.uiState.collect { } }
        viewModel.favorite.propose("Déjeuner") { nom, rang -> "$nom $rang" }
        advanceUntilIdle()

        viewModel.favorite.save("Déjeuner")
        advanceUntilIdle()

        val etat = viewModel.uiState.value as EntryUiState.Content
        assertNull(etat.favoriteProposal, "la boite doit se refermer")
        assertTrue(etat.favorite, "et l'etoile doit s'allumer")
        observation.cancel()
    }

    @Test
    fun `un nom deja pris laisse la boite ouverte et le dit`() = runTest(dispatcher) {
        // Un nom pris laisse la boite ouverte.
        val premier = viewModel()
        remplir(premier, premier.content().form.lines.single().id)
        premier.favorite.save("Déjeuner")
        advanceUntilIdle()

        val second = viewModel()
        remplir(second, second.content().form.lines.single().id)
        val observation = backgroundScope.launch { second.uiState.collect { } }
        second.favorite.propose("Déjeuner") { nom, rang -> "$nom $rang" }
        advanceUntilIdle()
        // L'utilisateur efface la proposition et insiste avec le nom deja pris.
        second.favorite.save("Déjeuner")
        advanceUntilIdle()

        val etat = second.uiState.value as EntryUiState.Content
        assertTrue(etat.favoriteNameTaken, "le refus doit se dire")
        assertEquals("Déjeuner 2", etat.favoriteProposal, "la boite reste ouverte")
        observation.cancel()
    }

    @Test
    fun `un champ de macro laisse vide ressort inconnu dans le journal`() = runTest(dispatcher) {
        val viewModel = viewModel()
        remplir(viewModel, viewModel.content().form.lines.single().id)

        viewModel.onSave()

        assertNull(
            diary.dishes.single().entries.single().macros.fiber,
            "un champ vide veut dire inconnu, et il doit le rester jusqu'au journal",
        )
    }

    @Test
    fun `supprimer une ligne la retire du brouillon`() = runTest(dispatcher) {
        val viewModel = viewModel()
        ajouterAliment(viewModel, RIZ)
        advanceUntilIdle()
        val aSupprimer = viewModel.content().form.lines.first().id

        viewModel.onRemoveLine(aSupprimer)

        assertEquals(1, viewModel.content().form.lines.size)
    }

    @Test
    fun `le restant tient compte de ce qui est deja note`() = runTest(dispatcher) {
        diary.setContent(listOf(platDeja(kcal = 600.0)))
        val viewModel = viewModel()
        remplir(viewModel, viewModel.content().form.lines.single().id, kcal = "500")

        val impact = viewModel.content().impact!!

        assertEquals(500.0, impact.draftKcal)
        assertEquals(objectif.daily.kcal - 1100.0, impact.remainingKcal)
    }

    /**
     * Le brouillon paraît sans attendre la journée (temps virtuel : sans la correction,
     * l'écran ne s'ouvrirait jamais).
     */
    @Test
    fun `le brouillon parait sans attendre la journee`() = runTest(dispatcher) {
        val journeeMuette = object : Goals by goals {
            override fun observeGoalOn(date: LocalDate): Flow<Goal?> = flow { awaitCancellation() }
        }
        val viewModel = viewModel(objectifs = journeeMuette)

        val ouvert = withTimeout(OUVERTURE_MILLIS) { viewModel.content() }

        assertEquals(1, ouvert.form.lines.size)
        assertNull(ouvert.impact)
    }

    @Test
    fun `un echec d ecriture conserve la saisie`() = runTest(dispatcher) {
        val viewModel = viewModel()
        remplir(viewModel, viewModel.content().form.lines.single().id)
        diary.failure = IllegalStateException("disque plein")

        viewModel.onSave()

        val state = viewModel.uiState.value
        assertTrue(state is EntryUiState.Error)
        assertEquals("Riz", (state as EntryUiState.Error).form.lines.single().name)
    }

    @Test
    fun `reessayer apres un echec rend la saisie enregistrable`() = runTest(dispatcher) {
        val viewModel = viewModel()
        remplir(viewModel, viewModel.content().form.lines.single().id)
        diary.failure = IllegalStateException("disque plein")
        viewModel.onSave()

        diary.failure = null
        viewModel.onRetry()
        viewModel.onSave()

        assertEquals(EntryUiState.Saved, viewModel.uiState.value)
        assertEquals(1, diary.dishes.size)
    }

    @Test
    fun `une proposition ouvre autant de lignes que le modele en a rendues`() = runTest(dispatcher) {
        // Une proposition deposee arrive en brouillon.
        runBlocking { catalogue.save(RIZ) }
        deposer(item("riz", 1.0), item("tofu fume", 80.0))

        val state = viewModel(proposal = true).content()

        assertEquals(listOf(RIZ.name, "tofu fume"), state.form.lines.map { it.name })
        assertEquals(EntrySource.TEXT_AI, state.form.source)
        // La marque de suggestion traverse le formulaire.
        assertNotNull(state.form.lines.first().suggestion, "une ligne proposee doit le dire")
    }

    @Test
    fun `une proposition deja reprise ne se rejoue pas`() = runTest(dispatcher) {
        // Une proposition enregistree ne revient pas.
        deposer(item("riz", 1.0))
        viewModel(proposal = true).content()

        val etat = viewModel(proposal = true).uiState
            .filterIsInstance<EntryUiState.Unavailable>()
            .first()

        assertEquals(EntryUiState.Unavailable, etat)
    }

    @Test
    fun `un plat introuvable se dit au lieu de s inventer`() = runTest(dispatcher) {
        val etat = viewModel(dishId = "plat-disparu").uiState
            .filterIsInstance<EntryUiState.Unavailable>()
            .first()

        assertEquals(EntryUiState.Unavailable, etat)
    }

    @Test
    fun `rouvrir un plat rend ses lignes telles qu elles ont ete figees`() = runTest(dispatcher) {
        val neuf = viewModel()
        remplir(neuf, neuf.content().form.lines.single().id, nom = "Riz", kcal = "195")
        neuf.onSave()
        val platId = diary.dishes.single().id

        val relu = viewModel(dishId = platId.value).content()

        val ligne = relu.form.lines.single()
        assertEquals("Riz", ligne.name)
        assertEquals("150", ligne.quantity)
        assertEquals("195", ligne.macros[Macro.CALORIES])
        assertEquals(EntrySource.MANUAL, relu.form.source)
    }

    /** Une image choisie s'affiche tout de suite. */
    @Test
    fun `choisir une image la depose et l affiche`() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.onPhotoChosen(image)
        advanceUntilIdle()

        assertNotNull(viewModel.content().photo, "la vignette doit remplacer le cadre vide")
        assertEquals(1, viewModel.content().photoRevision)
    }

    /** Chaque choix fait avancer la révision (même chemin, décodage mémorisé). */
    @Test
    fun `chaque image choisie fait avancer la revision`() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.onPhotoChosen(image)
        advanceUntilIdle()
        viewModel.onPhotoChosen(autreImage)
        advanceUntilIdle()

        assertEquals(2, viewModel.content().photoRevision)
    }

    /** Retirer puis choisir garde la nouvelle image. */
    @Test
    fun `retirer puis choisir une image la garde a l enregistrement`() = runTest(dispatcher) {
        val viewModel = viewModel()
        remplir(viewModel, viewModel.content().form.lines.single().id)

        viewModel.onRemovePhoto()
        viewModel.onPhotoChosen(image)
        advanceUntilIdle()
        viewModel.onSave()
        advanceUntilIdle()

        val plat = diary.dishes.single().id
        assertNotNull(photos.photos[plat], "l image choisie apres un retrait doit survivre")
    }

    /** Une image rendue pendant l'ouverture reste. */
    @Test
    fun `une image rendue pendant l ouverture n est pas jetee`() = runTest(dispatcher) {
        val depot = DepotRetenu(photos)
        val viewModel = viewModel(depot = depot)

        viewModel.onPhotoChosen(image)
        depot.relacher()
        advanceUntilIdle()

        assertNotNull(viewModel.content().photo, "la photo prise doit survivre a l ouverture du brouillon")
    }

    // --- Ce que quitter perdrait ----------------------------------------

    @Test
    fun `une saisie neuve intacte se quitte sans question`() = runTest(dispatcher) {
        // Un formulaire vide ne demande rien.
        assertFalse(viewModel().content().unsaved)
    }

    @Test
    fun `un nom tape suffit a rendre la saisie precieuse`() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.onLineEdit(viewModel.content().form.lines.single().id, LineEdit.Name("Riz"))

        assertTrue(viewModel.content().unsaved)
    }

    @Test
    fun `une proposition intacte se perdrait, elle ne se rejoue pas`() = runTest(dispatcher) {
        // Une proposition non enregistree demande.
        deposer(item("riz", 1.0))

        assertTrue(viewModel(proposal = true).content().unsaved)
    }

    @Test
    fun `un plat relu ne demande rien tant qu il n a pas change`() = runTest(dispatcher) {
        // Il est deja dans la base : quitter sans y toucher ne perd rien.
        val neuf = viewModel()
        remplir(neuf, neuf.content().form.lines.single().id)
        neuf.onSave()
        val relu = viewModel(dishId = diary.dishes.single().id.value)

        assertFalse(relu.content().unsaved, "intact, il se quitte librement")

        relu.onLineEdit(relu.content().form.lines.single().id, LineEdit.Quantity("200"))

        assertTrue(relu.content().unsaved, "modifie, il perdrait la modification")
    }

    @Test
    fun `une image choisie sur un plat relu se perdrait`() = runTest(dispatcher) {
        val neuf = viewModel()
        remplir(neuf, neuf.content().form.lines.single().id)
        neuf.onSave()
        val relu = viewModel(dishId = diary.dishes.single().id.value)

        relu.onPhotoChosen(image)
        advanceUntilIdle()

        assertTrue(relu.content().unsaved)
    }

    @Test
    fun `le favori qu on corrige ne demande que s il a change`() = runTest(dispatcher) {
        // Un favori intact ne demande rien.
        val premier = viewModel()
        remplir(premier, premier.content().form.lines.single().id)
        premier.favorite.propose("Flocons") { nom, rang -> "$nom $rang" }
        advanceUntilIdle()
        premier.favorite.save("Flocons")
        advanceUntilIdle()
        val editeur = viewModel(favoriteId = favoris.all.single().id.value, editingFavorite = true)

        assertFalse(editeur.content().unsaved, "intact, il se quitte librement")

        remplir(editeur, editeur.content().form.lines.single().id, kcal = "220")

        assertTrue(editeur.content().unsaved, "corrige, il perdrait la correction")
    }

    // --- La mort du processus ---------------------------------------------

    @Test
    fun `une saisie en cours survit a la mort du processus`() = runTest(dispatcher) {
        // Le texte revient tel que tape.
        val handle = route()
        val avant = viewModel(handle = handle)
        val id = avant.content().form.lines.single().id
        remplir(avant, id, nom = "Riz", kcal = "19")
        avant.onLineEdit(id, LineEdit.Quantity("150,"))

        val apres = viewModel(handle = handle).content()

        assertEquals(avant.content().form, apres.form)
        assertEquals("150,", apres.form.lines.single().quantity)
    }

    @Test
    fun `une proposition d IA survit a la mort du processus, alors qu elle ne se rejoue pas`() = runTest(dispatcher) {
        // La proposition survit a la mort du processus.
        runBlocking { catalogue.save(RIZ) }
        deposer(item("riz", 1.0), item("tofu fume", 80.0))
        val handle = route(proposal = true)
        val avant = viewModel(handle = handle).content()

        val apres = viewModel(handle = handle).settled()

        assertTrue(apres is EntryUiState.Content, "la proposition revient, au lieu d'un ecran vide")
        assertEquals(avant.form, (apres as EntryUiState.Content).form)
        assertNotNull(apres.form.lines.first().suggestion, "et elle se dit toujours proposee")
    }

    @Test
    fun `la photo choisie revient avec le brouillon`() = runTest(dispatcher) {
        // Rouvrir depuis la route viderait le depot, ou elle attend justement.
        val handle = route()
        val avant = viewModel(handle = handle)
        avant.onPhotoChosen(image)
        advanceUntilIdle()

        val apres = viewModel(handle = handle).content()

        assertNotNull(apres.photo)
        assertEquals(avant.content().photo, apres.photo)
    }

    @Test
    fun `une photo qui n est plus la ne revient pas`() = runTest(dispatcher) {
        val handle = route()
        val avant = viewModel(handle = handle)
        avant.onPhotoChosen(image)
        advanceUntilIdle()
        runBlocking { photos.discardStaged() }

        assertNull(viewModel(handle = handle).content().photo, "un chemin n'est qu'une promesse")
    }

    @Test
    fun `un plat relu garde ce qu il etait a l ouverture`() = runTest(dispatcher) {
        // Le formulaire d'ouverture aussi.
        val neuf = viewModel()
        remplir(neuf, neuf.content().form.lines.single().id)
        neuf.onSave()
        val handle = route(dishId = diary.dishes.single().id.value)
        val intact = viewModel(handle = handle)
        intact.content()

        assertFalse(viewModel(handle = handle).content().unsaved, "intact, il le reste")

        remplir(intact, intact.content().form.lines.single().id, kcal = "220")

        assertTrue(viewModel(handle = handle).content().unsaved, "corrige, il perdrait la correction")
    }

    @Test
    fun `une memoire illisible fait repartir de la route`() = runTest(dispatcher) {
        val handle = route().apply { set("hexavore.entry.memory", "{ pas du json") }

        val state = viewModel(handle = handle).content()

        assertEquals(1, state.form.lines.size)
        assertTrue(state.form.lines.single().name.isEmpty(), "une saisie neuve, comme sans memoire")
    }

    @Test
    fun `un repas enregistre ne revient pas`() = runTest(dispatcher) {
        // Ecrit, il n'est plus garde.
        val handle = route()
        val avant = viewModel(handle = handle)
        remplir(avant, avant.content().form.lines.single().id)
        avant.onSave()

        assertFalse(handle.contains("hexavore.entry.memory"))
    }

    @Test
    fun `un produit scanne ouvre un plat marque code-barres`() = runTest {
        // L'argument du scan est bien lu.
        runBlocking { catalogue.save(RIZ) }

        val etat = viewModel(scannedFoodId = RIZ.id.value).content()

        assertEquals(EntrySource.BARCODE, etat.form.source)
        assertEquals(listOf(RIZ.name), etat.form.lines.map { it.name })
    }
}

/** Un dépôt dont le vidage attend qu'on le relâche. */
private class DepotRetenu(private val depot: DishPhotos) : DishPhotos by depot {
    private val porte = CompletableDeferred<Unit>()

    fun relacher() {
        porte.complete(Unit)
    }

    override suspend fun discardStaged() {
        porte.await()
        depot.discardStaged()
    }
}
