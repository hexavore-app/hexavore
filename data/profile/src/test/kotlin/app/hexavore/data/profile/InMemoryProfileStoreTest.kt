package app.hexavore.data.profile

import app.hexavore.core.testing.InMemoryGoals
import app.hexavore.core.testing.InMemoryProfiles
import app.hexavore.core.testing.InMemoryWeightLog

/** Le contrat joué sur les faux, à côté du vrai. */
class InMemoryProfileStoreTest : ProfileStoreContract() {
    override fun store() = ProfileStoreView(
        profiles = InMemoryProfiles(),
        weights = InMemoryWeightLog(),
        goals = InMemoryGoals(),
    )
}
