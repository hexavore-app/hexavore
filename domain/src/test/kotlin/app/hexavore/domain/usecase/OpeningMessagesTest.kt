package app.hexavore.domain.usecase

import app.hexavore.core.testing.FixedClock
import app.hexavore.core.testing.InMemoryAppearanceSettings
import app.hexavore.core.testing.InMemoryOpeningLedger
import app.hexavore.domain.opening.Novelty
import app.hexavore.domain.opening.OpeningAnswer
import app.hexavore.domain.opening.OpeningMessage
import app.hexavore.domain.opening.OpeningRecord
import app.hexavore.domain.opening.OpeningRules
import app.hexavore.domain.opening.OpeningSituation
import app.hexavore.domain.opening.OpeningTip
import app.hexavore.domain.progress.GrowthKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.LocalDate

/**
 * Le rythme des messages à l'ouverture, et surtout quand l'accueil se tait. Chaque
 * ouverture du décor avance l'horloge d'une heure.
 */
internal class OpeningMessagesTest {
    private val clock = FixedClock.atNoon(LocalDate.of(2026, 10, 25))

    // Le choix de ce qui pousse a ses propres cas, en fin de fichier : ici il est fait.
    private val ledger = InMemoryOpeningLedger(OpeningRecord(growthOffered = true))
    private var situation = OpeningSituation(aiConfigured = false, tourSeen = true, crashPending = false)
    private val appearance = InMemoryAppearanceSettings()
    private val messages = OpeningMessages(ledger, ledger, { situation }, clock, appearance, installed = INSTALLEE)

    private val hier = LocalDate.of(2026, 10, 24)
    private val avantHier = hier.minusDays(1)

    @Test
    fun `la premiere ouverture compte, et ne dit rien`() = runTest {
        assertNull(ouvrir())

        assertEquals(1, ledger.record.openings)
    }

    @Test
    fun `un retour avant trente minutes n est pas une ouverture`() = runTest {
        // Dix retours sur l'accueil pendant un repas font une ouverture.
        ouvrir()

        revenirApres(OpeningRules.ABSENCE.minusMinutes(1))

        assertEquals(1, ledger.record.openings)
    }

    @Test
    fun `trente minutes d absence font une ouverture`() = runTest {
        ouvrir()

        revenirApres(OpeningRules.ABSENCE)

        assertEquals(2, ledger.record.openings)
    }

    @Test
    fun `rien avant la troisieme ouverture, et la demande d avis a la troisieme`() = runTest {
        // Le jour meme de l'installation, sans un plat note : rien ne la fait attendre.
        assertNull(ouvrir())
        assertNull(ouvrir())

        assertEquals(OpeningMessage.Rating, ouvrir())
    }

    @Test
    fun `apres la demande d avis, les astuces`() = runTest {
        troisiemeOuverture()
        messages.answer(OpeningAnswer.LATER)

        assertEquals(OpeningMessage.Tip(OpeningTip.FREE_KEY), List(OpeningRules.SPACING) { ouvrir() }.last())
    }

    @Test
    fun `une demande d avis close laisse la premiere place a l astuce`() = runTest {
        avisDejaDonne()

        assertEquals(OpeningMessage.Tip(OpeningTip.FREE_KEY), troisiemeOuverture())
    }

    @Test
    fun `avec une cle, l astuce de la cle gratuite passe son tour`() = runTest {
        avisDejaDonne()
        situation = situation.copy(aiConfigured = true)

        assertEquals(OpeningMessage.Tip(OpeningTip.QUARTER_SOURCES), troisiemeOuverture())
    }

    @Test
    fun `un message au plus toutes les quatre ouvertures`() = runTest {
        avisDejaDonne()
        troisiemeOuverture()

        val suivantes = List(OpeningRules.SPACING) { ouvrir() }

        assertEquals(listOf(null, null, null), suivantes.dropLast(1))
        assertEquals(OpeningMessage.Tip(OpeningTip.QUARTER_SOURCES), suivantes.last())
    }

    @Test
    fun `une astuce ne parait qu une fois, et elles finissent`() = runTest {
        avisDejaDonne()
        val vues = List(OpeningRules.FIRST_MESSAGE + OpeningRules.SPACING * OpeningTip.entries.size) { ouvrir() }
            .filterIsInstance<OpeningMessage.Tip>()
            .map { it.tip }

        // Sans cle : toutes, sauf la photo et l'estimation qui en demandent une.
        assertEquals(OpeningTip.entries.filter { it.audience.includes(false) }, vues)
    }

    @Test
    fun `ne plus afficher d astuces les eteint, jusqu aux reglages`() = runTest {
        avisDejaDonne()
        troisiemeOuverture()

        messages.answer(OpeningAnswer.NO_MORE_TIPS)

        assertFalse(ledger.observe().first())
        assertNull(List(OpeningRules.SPACING) { ouvrir() }.last())
    }

    @Test
    fun `pendant le tour, rien ne parait`() = runTest {
        // C'est le tour qui parle, et deux voix a la fois ne se lisent pas.
        situation = situation.copy(tourSeen = false)

        assertNull(troisiemeOuverture())
    }

    @Test
    fun `un rapport de plantage passe seul`() = runTest {
        situation = situation.copy(crashPending = true)

        assertNull(troisiemeOuverture())
    }

    // --- Jokers -------------------------------------------------------------------

    @Test
    fun `un joker pose s annonce a l ouverture suivante, sans attendre son tour`() = runTest {
        avisDejaDonne()
        troisiemeOuverture()
        situation = situation.copy(frozen = setOf(hier))

        // Juste apres une astuce : le rythme des messages ne le retient pas.
        assertEquals(OpeningMessage.JokerUsed(setOf(hier)), ouvrir())
    }

    @Test
    fun `un joker ne s annonce qu une fois`() = runTest {
        situation = situation.copy(frozen = setOf(hier))
        ouvrir()

        val ensuite = List(OpeningRules.SPACING * 2) { ouvrir() }

        assertTrue(ensuite.none { it is OpeningMessage.JokerUsed })
    }

    @Test
    fun `seuls les jours geles depuis la derniere annonce s annoncent`() = runTest {
        situation = situation.copy(frozen = setOf(avantHier))
        ouvrir()

        situation = situation.copy(frozen = setOf(avantHier, hier))

        assertEquals(OpeningMessage.JokerUsed(setOf(hier)), ouvrir())
    }

    @Test
    fun `un joker attend la fin du tour et du rapport de plantage`() = runTest {
        situation = situation.copy(frozen = setOf(hier), crashPending = true)
        assertNull(ouvrir())

        situation = situation.copy(crashPending = false)

        assertEquals(OpeningMessage.JokerUsed(setOf(hier)), ouvrir())
    }

    @Test
    fun `plus tard repousse la demande de dix ouvertures`() = runTest {
        demandeAvisDue()
        messages.answer(OpeningAnswer.LATER)

        // Elle revient au premier message du a partir de la dixieme ouverture suivante.
        val ensuite = List(OpeningRules.RATING_SNOOZE + OpeningRules.SPACING) { ouvrir() }
        val retour = ensuite.indexOf(OpeningMessage.Rating) + 1

        assertTrue(retour > 0, "la demande ne revient jamais")
        assertTrue(retour >= OpeningRules.RATING_SNOOZE, "la demande revient trop tot : $retour")
    }

    @Test
    fun `une etoile, deja note ou ne plus demander closent la demande pour de bon`() = runTest {
        listOf(OpeningAnswer.RATED, OpeningAnswer.ALREADY_RATED, OpeningAnswer.NEVER).forEach { reponse ->
            ledger.record = ledger.record.copy(ratingClosed = false, lastMessageAt = null)
            demandeAvisDue()

            messages.answer(reponse)

            val ensuite = List(OpeningRules.RATING_SNOOZE * 2) { ouvrir() }
            assertFalse(OpeningMessage.Rating in ensuite, "$reponse laisse revenir la demande")
        }
    }

    // --- Decor ------------------------------------------------------------------

    /** Une heure plus tard, l'accueil parait, puis s'efface. */
    private suspend fun ouvrir(): OpeningMessage? {
        clock.instant = clock.instant.plus(Duration.ofHours(1))
        return messages.onHomeStarted().also { messages.onHomeStopped() }
    }

    private suspend fun revenirApres(absence: Duration) {
        clock.instant = clock.instant.plus(absence)
        messages.onHomeStarted()
    }

    /** Les deux premières ouvertures, muettes, puis celle qui peut parler. */
    private suspend fun troisiemeOuverture(): OpeningMessage? {
        repeat(OpeningRules.FIRST_MESSAGE - 1) { ouvrir() }
        return ouvrir()
    }

    // --- Ce qui pousse ---------------------------------------------------------------

    @Test
    fun `le choix de ce qui pousse passe avant la demande d avis, une fois, a l etape atteinte`() = runTest {
        ledger.record = OpeningRecord()
        situation = situation.copy(stage = 3)

        assertEquals(OpeningMessage.GrowthChoice(stage = 3), troisiemeOuverture())
        assertEquals(OpeningMessage.Rating, List(OpeningRules.SPACING) { ouvrir() }.last())
    }

    @Test
    fun `choisir le cristal l enregistre dans l apparence`() = runTest {
        messages.answer(OpeningAnswer.GROWTH_CRYSTAL)

        assertEquals(GrowthKind.CRYSTAL, appearance.currentGrowthKind)
    }

    @Test
    fun `refermer le choix garde l arbre`() = runTest {
        ledger.record = OpeningRecord()
        troisiemeOuverture()

        messages.answer(OpeningAnswer.SEEN)

        assertEquals(GrowthKind.PLANT, appearance.currentGrowthKind)
        assertTrue(ledger.record.growthOffered)
    }

    // --- La girouette --------------------------------------------------------------

    @Test
    fun `une installation neuve note sa version et ne dit rien de neuf`() = runTest {
        assertNull(ouvrir())

        assertEquals(INSTALLEE, ledger.record.versionSeen)
        assertFalse(List(OpeningRules.SPACING * 2) { ouvrir() }.any { it is OpeningMessage.News })
    }

    @Test
    fun `une mise a jour depuis la 1_2_0 montre tout ce qui a suivi`() = runTest {
        depuisLaVersion12()

        assertEquals(OpeningMessage.News(Novelty.between(OpeningRules.UNRECORDED_VERSION, INSTALLEE)), ouvrir())
        assertEquals(INSTALLEE, ledger.record.versionSeen)
    }

    @Test
    fun `les nouveautes ne se disent qu une fois`() = runTest {
        depuisLaVersion12()
        ouvrir()

        assertFalse(List(OpeningRules.SPACING * 2) { ouvrir() }.any { it is OpeningMessage.News })
    }

    @Test
    fun `les nouveautes n attendent pas la fin de l absence`() = runTest {
        // La mise a jour relance l'application : l'accueil revient vite, et c'est a ce retour qu'elles parlent.
        depuisLaVersion12()

        clock.instant = clock.instant.plus(Duration.ofMinutes(1))

        assertTrue(messages.onHomeStarted() is OpeningMessage.News)
    }

    @Test
    fun `pendant le tour ou a cote d un plantage, les nouveautes attendent`() = runTest {
        depuisLaVersion12()
        situation = situation.copy(tourSeen = false)
        assertNull(ouvrir())
        situation = situation.copy(tourSeen = true, crashPending = true)
        assertNull(ouvrir())

        situation = situation.copy(crashPending = false)

        assertTrue(ouvrir() is OpeningMessage.News)
    }

    @Test
    fun `les nouveautes occupent l ouverture, le joker attend la suivante`() = runTest {
        depuisLaVersion12()
        situation = situation.copy(frozen = setOf(hier))

        assertTrue(ouvrir() is OpeningMessage.News)
        assertEquals(OpeningMessage.JokerUsed(setOf(hier)), ouvrir())
    }

    @Test
    fun `une version sans nouveautes se tait, et se note`() = runTest {
        ledger.record = ledger.record.copy(openings = 20, versionSeen = INSTALLEE)
        val suivante = OpeningMessages(ledger, ledger, { situation }, clock, appearance, installed = INSTALLEE + 1)

        clock.instant = clock.instant.plus(Duration.ofHours(1))

        assertFalse(suivante.onHomeStarted() is OpeningMessage.News)
        assertEquals(INSTALLEE + 1, ledger.record.versionSeen)
    }

    @Test
    fun `la girouette tient lieu du choix de ce qui pousse, a l etape atteinte`() = runTest {
        depuisLaVersion12()
        ledger.record = ledger.record.copy(growthOffered = false)
        situation = situation.copy(stage = 4)

        val girouette = ouvrir()

        assertEquals(4, (girouette as OpeningMessage.News).stage)
        assertTrue(ledger.record.growthOffered)
        assertFalse(List(OpeningRules.SPACING * 2) { ouvrir() }.any { it is OpeningMessage.GrowthChoice })
    }

    /** Un registre de la 1.2.0 : des ouvertures, pas de version notée, la demande d'avis close. */
    private fun depuisLaVersion12() {
        ledger.record = ledger.record.copy(openings = 20, lastSeenAt = clock.instant, ratingClosed = true)
    }

    /** La demande d'avis a déjà eu sa réponse : la première place revient aux astuces. */
    private fun avisDejaDonne() {
        ledger.record = ledger.record.copy(ratingClosed = true)
    }

    /** Les ouvertures jusqu'à la demande d'avis, pas une de plus. */
    private suspend fun demandeAvisDue() {
        repeat(OpeningRules.FIRST_MESSAGE + OpeningRules.SPACING) {
            if (ouvrir() == OpeningMessage.Rating) return
        }
        error("le decor n'a pas amene la demande d'avis")
    }
}

/** La version de ce décor : la dernière qui a des nouveautés. */
private val INSTALLEE = Novelty.entries.maxOf(Novelty::version)
