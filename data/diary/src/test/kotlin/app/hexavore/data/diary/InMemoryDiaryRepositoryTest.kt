package app.hexavore.data.diary

import app.hexavore.core.testing.InMemoryDiaryRepository

/** Le contrat joué sur le faux. `diary` et `citations` sont le même objet. */
class InMemoryDiaryRepositoryTest : DiaryContract() {
    override fun open(): OpenJournal {
        val journal = InMemoryDiaryRepository()
        // Pas de catalogue, pas de cle etrangere.
        return OpenJournal(diary = journal, citations = journal, givenFood = {})
    }
}
