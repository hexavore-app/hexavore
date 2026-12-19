package app.hexavore.feature.entry

/** Les nœuds que les tests désignent sans lire leur texte. */
object EntryTestTags {
    /** La ligne repliée d'un aliment : un appui ouvre son tiroir. */
    const val LINE = "entry_line"

    /** Le champ de quantité d'une ligne. */
    const val QUANTITY = "entry_quantity"

    /** Le retrait d'une ligne. */
    const val REMOVE_LINE = "entry_remove_line"
    const val ADD_LINE = "entry_add_line"
    const val SAVE = "entry_save"
    const val CANCEL = "entry_cancel"

    // Les états sans brouillon.
    const val UNAVAILABLE = "entry_unavailable"
    const val WRITE_FAILED = "entry_write_failed"
    const val RETRY = "entry_retry"
    const val CLOSE = "entry_close"
}
