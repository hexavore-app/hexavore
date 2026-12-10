package app.hexavore.core.testing

import app.hexavore.domain.identity.IdGenerator

/**
 * Des identifiants prévisibles (`id-1`, `id-2`…), pour affirmer quel plat a été écrit.
 *
 * @param prefix pour distinguer deux générateurs dans un message d'échec.
 */
class SequentialIdGenerator(private val prefix: String = "id") : IdGenerator {
    private var count = 0

    override fun next(): String = "$prefix-${++count}"
}
