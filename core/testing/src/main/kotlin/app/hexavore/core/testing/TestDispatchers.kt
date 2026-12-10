package app.hexavore.core.testing

import app.hexavore.domain.concurrency.DispatcherProvider
import kotlinx.coroutines.CoroutineDispatcher

/** Les trois dispatchers rabattus sur celui du test, pour ne rien attendre d'un vrai pool. */
class TestDispatchers(private val dispatcher: CoroutineDispatcher) : DispatcherProvider {
    override val main: CoroutineDispatcher get() = dispatcher

    override val default: CoroutineDispatcher get() = dispatcher

    override val io: CoroutineDispatcher get() = dispatcher
}
