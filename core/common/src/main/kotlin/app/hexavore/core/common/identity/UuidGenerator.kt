package app.hexavore.core.common.identity

import app.hexavore.domain.identity.IdGenerator
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Des UUIDv4 de `java.util.UUID` (122 bits d'un `SecureRandom`). */
@Singleton
class UuidGenerator @Inject constructor() : IdGenerator {
    override fun next(): String = UUID.randomUUID().toString()
}
