package app.hexavore

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import app.hexavore.core.designsystem.R as DesignStrings
import app.hexavore.feature.onboarding.R as OnboardingStrings

/**
 * Les deux premiers écrans d'une installation neuve. À part d'[AppJourneyTest], qui écrit
 * un objectif (et saute donc l'onboarding) ; s'exécute sur une installation fraîche.
 */
@RunWith(AndroidJUnit4::class)
class OnboardingJourneyTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private val device: UiDevice get() = UiDevice.getInstance(instrumentation)

    @Test
    fun l_onboarding_accueille_puis_demande_qui_vous_etes() {
        ActivityScenario.launch(MainActivity::class.java)
        attend(OnboardingStrings.string.onboarding_welcome_title)
        attend(DesignStrings.string.ds_medical_disclaimer)

        // La case, puis Continuer : le bouton reste inerte sans elle.
        clique(texte(DesignStrings.string.ds_medical_disclaimer))
        clique(texte(OnboardingStrings.string.onboarding_next))

        attend(OnboardingStrings.string.onboarding_you_title)
        // La phrase de confidentialite, a l'endroit ou l'on commence a saisir.
        attend(OnboardingStrings.string.onboarding_privacy)
    }

    private fun texte(id: Int): String = context.getString(id)

    private fun attend(id: Int) {
        val libelle = texte(id)
        repeat(ESSAIS) { if (voit(libelle)) return }
        fail("L'onboarding n'a jamais montre : $libelle")
    }

    private fun voit(libelle: String): Boolean =
        device.wait(Until.hasObject(By.textContains(libelle)), PAS_MS) == true ||
            device.wait(Until.hasObject(By.descContains(libelle)), PAS_MS) == true

    private fun clique(libelle: String) {
        val cible = device.findObject(By.textContains(libelle)) ?: device.findObject(By.descContains(libelle))
        requireNotNull(cible) { "Introuvable : $libelle" }.click()
        device.waitForIdle(PAS_MS)
    }

    private companion object {
        const val ESSAIS = 20
        const val PAS_MS = 500L
    }
}
