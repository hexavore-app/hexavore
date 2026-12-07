package app.hexavore.domain.identity

/**
 * D'où viennent les identifiants (UUIDv4). Un port, comme `Clock`, pour qu'un test vérifie
 * les identifiants écrits.
 */
fun interface IdGenerator {
    /** Un identifiant qui n'a jamais été rendu et ne le sera jamais deux fois. */
    fun next(): String
}
