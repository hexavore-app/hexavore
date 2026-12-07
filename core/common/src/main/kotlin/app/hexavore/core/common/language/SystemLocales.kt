package app.hexavore.core.common.language

import android.content.res.Resources
import app.hexavore.domain.language.SystemLanguages
import javax.inject.Inject

/**
 * Les langues réglées sur l'appareil, dans l'ordre.
 *
 * `Resources.getSystem()` et non le `Context` : depuis Android 13, les langues de
 * l'application portent la langue imposée en tête, et « suivre le système » se
 * verrouillerait sur le dernier choix. Relu à chaque appel. La règle est dans
 * [app.hexavore.domain.language.ContentLanguage.ofTag].
 */
class SystemLocales @Inject constructor() : SystemLanguages {
    override fun tags(): List<String> {
        val locales = Resources.getSystem().configuration.locales
        return List(locales.size()) { index -> locales[index].toLanguageTag() }
    }
}
