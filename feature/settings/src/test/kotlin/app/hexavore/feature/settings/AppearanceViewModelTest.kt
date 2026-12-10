package app.hexavore.feature.settings

import app.hexavore.core.testing.InMemoryAppearanceSettings
import app.hexavore.core.testing.InMemoryLanguageSettings
import app.hexavore.core.testing.InMemoryProfiles
import app.hexavore.domain.appearance.DishDisplayStyle
import app.hexavore.domain.appearance.ThemeMode
import app.hexavore.domain.profile.Activity
import app.hexavore.domain.profile.Sex
import app.hexavore.domain.profile.UnitSystem
import app.hexavore.domain.profile.UserProfile
import app.hexavore.domain.profile.WeeklySessions
import app.hexavore.domain.profile.WorkActivity
import app.hexavore.domain.progress.GrowthKind
import app.hexavore.domain.usecase.ChooseUnitSystem
import app.hexavore.domain.usecase.ObserveDishStyle
import app.hexavore.domain.usecase.ObserveGrowthKind
import app.hexavore.domain.usecase.ObserveUnitSystem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.LocalDate

/**
 * L'apparence, lue et écrite. Le thème par défaut suit le système : une mise à jour ne
 * change pas les couleurs.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class AppearanceViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val settings = InMemoryAppearanceSettings()
    private val profils = InMemoryProfiles()

    @BeforeEach
    fun installer() = Dispatchers.setMain(dispatcher)

    @AfterEach
    fun retirer() = Dispatchers.resetMain()

    @Test
    fun `sans rien de choisi, l ecran suit le systeme`() = runTest(dispatcher) {
        assertEquals(ThemeMode.SYSTEM, modele().uiState.value.theme)
    }

    @Test
    fun `choisir un theme l enregistre et le montre`() = runTest(dispatcher) {
        val modele = modele()

        modele.onTheme(ThemeMode.DARK)
        advanceUntilIdle()

        assertEquals(ThemeMode.DARK, settings.current, "le magasin garde le choix")
        assertEquals(ThemeMode.DARK, modele.uiState.value.theme, "l ecran le montre")
    }

    @Test
    fun `revenir au systeme est un choix comme un autre`() = runTest(dispatcher) {
        // « Suivre le systeme » se range explicitement.
        val modele = modele()

        modele.onTheme(ThemeMode.LIGHT)
        modele.onTheme(ThemeMode.SYSTEM)
        advanceUntilIdle()

        assertEquals(ThemeMode.SYSTEM, settings.current)
    }

    @Test
    fun `un magasin d un autre theme s affiche tel quel`() = runTest(dispatcher) {
        val modele = modeleDe(InMemoryAppearanceSettings(initial = ThemeMode.LIGHT))
        advanceUntilIdle()

        assertEquals(ThemeMode.LIGHT, modele.uiState.value.theme)
    }

    @Test
    fun `un magasin illisible laisse l ecran ouvert, sur le systeme`() = runTest(dispatcher) {
        // Un fichier abime retombe sur le defaut.
        val modele = modeleDe(InMemoryAppearanceSettings(initial = ThemeMode.DARK, failure = true))
        advanceUntilIdle()

        assertEquals(ThemeMode.SYSTEM, modele.uiState.value.theme)
    }

    @Test
    fun `sans profil, l ecran montre le metrique`() = runTest(dispatcher) {
        // Sans profil, metrique.
        assertEquals(UnitSystem.METRIC, modele().uiState.value.units)
    }

    @Test
    fun `choisir un systeme l ecrit sur le profil`() = runTest(dispatcher) {
        profils.save(PROFIL)
        val modele = modele()

        modele.onUnits(UnitSystem.IMPERIAL)
        advanceUntilIdle()

        assertEquals(UnitSystem.IMPERIAL, profils.observeProfile().first()!!.unitSystem)
        assertEquals(UnitSystem.IMPERIAL, modele.uiState.value.units)
    }

    @Test
    fun `sans profil, choisir ne fait rien et ne casse rien`() = runTest(dispatcher) {
        // Sans profil, ni profil vide cree ni chute.
        val modele = modele()

        modele.onUnits(UnitSystem.IMPERIAL)
        advanceUntilIdle()

        assertEquals(UnitSystem.METRIC, modele.uiState.value.units)
    }

    private fun modele() = modeleDe(settings)

    @Test
    fun `sans rien de choisi, les plats s affichent en simplifie`() = runTest(dispatcher) {
        // Le style simple par defaut.
        assertEquals(DishDisplayStyle.SIMPLE, modele().uiState.value.dishStyle)
    }

    @Test
    fun `choisir le detaille l enregistre et le montre`() = runTest(dispatcher) {
        val modele = modele()

        modele.onDishStyle(DishDisplayStyle.DETAILED)
        advanceUntilIdle()

        assertEquals(DishDisplayStyle.DETAILED, modele.uiState.value.dishStyle)
        assertEquals(
            DishDisplayStyle.DETAILED,
            settings.currentStyle,
            "le choix doit etre ecrit, pas seulement affiche",
        )
    }

    @Test
    fun `choisir le cristal l enregistre et le montre`() = runTest(dispatcher) {
        val modele = modele()
        assertEquals(GrowthKind.PLANT, modele.uiState.value.growthKind)

        modele.onGrowthKind(GrowthKind.CRYSTAL)
        advanceUntilIdle()

        assertEquals(GrowthKind.CRYSTAL, modele.uiState.value.growthKind)
        assertEquals(GrowthKind.CRYSTAL, settings.currentGrowthKind, "le choix doit etre ecrit, pas seulement affiche")
    }

    @Test
    fun `un magasin illisible laisse l ecran ouvert, sur le simplifie`() = runTest(dispatcher) {
        // Le repli est le simple.
        val abime = InMemoryAppearanceSettings(initialStyle = DishDisplayStyle.DETAILED, failure = true)

        assertEquals(DishDisplayStyle.SIMPLE, modeleDe(abime).uiState.value.dishStyle)
    }

    /**
     * Trois sources : profil (unites), magasin d'apparence (theme, style), plateforme
     * (langue).
     */
    private fun modeleDe(
        apparence: InMemoryAppearanceSettings,
        langues: InMemoryLanguageSettings = InMemoryLanguageSettings(),
    ) = AppearanceViewModel(
        settings = apparence,
        languages = langues,
        chooseUnits = ChooseUnitSystem(profils),
        observeUnits = ObserveUnitSystem(profils),
        observeDishStyle = ObserveDishStyle(apparence),
        observeGrowthKind = ObserveGrowthKind(apparence),
    )

    private companion object {
        val PROFIL = UserProfile(
            birthDate = LocalDate.of(1990, 5, 4),
            sex = Sex.MALE,
            heightCm = 178.0,
            activity = Activity(WorkActivity.ON_FEET, WeeklySessions(3)),
        )
    }
}
