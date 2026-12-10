package app.hexavore.domain.usecase

import app.hexavore.domain.profile.Profiles
import app.hexavore.domain.profile.UnitSystem
import kotlinx.coroutines.flow.first

/**
 * Change le système d'unités, sans rien convertir en base : il décide de ce qu'on montre et
 * saisit. Sans profil (avant l'onboarding), rien ne se passe.
 */
class ChooseUnitSystem(private val profiles: Profiles) {
    /** @return `false` quand il n'y a pas encore de profil. */
    suspend operator fun invoke(system: UnitSystem): Boolean {
        val profile = profiles.observeProfile().first() ?: return false

        profiles.save(profile.copy(unitSystem = system))
        return true
    }
}
