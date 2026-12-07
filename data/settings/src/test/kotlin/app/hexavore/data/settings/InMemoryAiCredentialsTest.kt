package app.hexavore.data.settings

import app.hexavore.core.testing.InMemoryAiCredentials
import app.hexavore.domain.ai.AiCredentials

/** Le contrat joué sur le faux, à côté de [StoredAiCredentialsTest]. */
class InMemoryAiCredentialsTest : AiCredentialsContract() {
    override fun store(): AiCredentialsView {
        val memoire = InMemoryAiCredentials()
        return object : AiCredentialsView, AiCredentials by memoire {
            override suspend fun current() = memoire.current()
        }
    }
}
