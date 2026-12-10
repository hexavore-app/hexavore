package app.hexavore.core.database

/**
 * Vide tout ce que l'utilisateur a écrit, sans ouvrir de transaction (l'appelant décide).
 * La base de l'ANSES vit dans un autre fichier, en lecture seule.
 */
fun HexavoreDatabase.eraseUserData() {
    USER_TABLES.forEach { openHelper.writableDatabase.execSQL("DELETE FROM $it") }
}

/**
 * Les tables du contenu utilisateur, parents d'abord. `food_entry` et `favorite_component`
 * partent par `CASCADE`.
 */
private val USER_TABLES = listOf(
    "favorite_dish",
    "dish",
    "food",
    "weight_entry",
    "goal",
    "profile",
    "progress",
    "unlocked_badge",
)
