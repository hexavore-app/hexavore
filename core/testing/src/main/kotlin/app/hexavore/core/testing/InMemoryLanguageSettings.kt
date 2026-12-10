package app.hexavore.core.testing

import app.hexavore.domain.language.LanguageMode
import app.hexavore.domain.language.LanguageSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * La langue réglée en mémoire, sur [LanguageMode.System]. [restore] se compte : le
 * démarrage doit l'appeler une fois.
 */
class InMemoryLanguageSettings(
    initial: LanguageMode = LanguageMode.System,
    /** Un fichier de préférences abîmé : la lecture jette, et l'écran doit tenir. */
    var failure: Boolean = false,
) : LanguageSettings {
    private val mode = MutableStateFlow(initial)

    /** Ce que le magasin porte, pour qu'un cas l'affirme sans passer par un flux. */
    val current: LanguageMode get() = mode.value

    var restored: Int = 0
        private set

    override fun observe(): Flow<LanguageMode> = mode.map {
        if (failure) error("Langue illisible") else it
    }

    override suspend fun choose(mode: LanguageMode) {
        this.mode.value = mode
    }

    override fun restore() {
        restored++
    }
}
