package app.hexavore.data.diary

import app.hexavore.core.testing.InMemoryFavoriteDishes
import app.hexavore.domain.diary.FavoriteDishes

/** Le contrat joué sur le faux. */
class InMemoryFavoriteDishesTest : FavoriteDishContract() {
    override fun favorites(): FavoriteDishes = InMemoryFavoriteDishes()
}
