package app.hexavore.core.testing

import app.hexavore.domain.profile.Profiles
import app.hexavore.domain.profile.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Le profil en mémoire. [save] remplace : il est unique. */
class InMemoryProfiles(initial: UserProfile? = null) : Profiles {
    private val state = MutableStateFlow(initial)

    /** Ce qui est enregistré, pour qu'un test l'affirme sans passer par un flux. */
    val saved: UserProfile? get() = state.value

    override fun observeProfile(): Flow<UserProfile?> = state

    override suspend fun save(profile: UserProfile) {
        state.value = profile
    }
}
