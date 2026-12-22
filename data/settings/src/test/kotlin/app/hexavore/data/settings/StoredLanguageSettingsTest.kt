package app.hexavore.data.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.language.ContentLanguage
import app.hexavore.domain.language.LanguageMode
import app.hexavore.domain.language.SystemLanguages
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.coroutines.CoroutineContext

/**
 * Appliquer une langue passe par le fil principal : avant Android 13, AppCompat y recrée les
 * activités, et un autre fil fait planter l'application.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class StoredLanguageSettingsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val preferences = context.getSharedPreferences("language-test", Context.MODE_PRIVATE)
    private val onMain = CountingDispatcher()
    private val dispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = onMain
        override val default: CoroutineDispatcher = UnconfinedTestDispatcher()
        override val io: CoroutineDispatcher = UnconfinedTestDispatcher()
    }

    @Test
    fun `choisir une langue l applique par le fil principal`() = runTest {
        val languages = StoredLanguageSettings(context, preferences, dispatchers, SystemLanguages { emptyList() })

        languages.choose(LanguageMode.Chosen(ContentLanguage.FRENCH))

        assertEquals(1, onMain.dispatches)
    }
}

/** Compte les passages par le fil principal, puis exécute sur le fil courant. */
private class CountingDispatcher : CoroutineDispatcher() {
    var dispatches = 0

    override fun dispatch(context: CoroutineContext, block: Runnable) {
        dispatches++
        block.run()
    }
}
