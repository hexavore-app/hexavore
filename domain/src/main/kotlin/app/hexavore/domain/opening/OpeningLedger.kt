package app.hexavore.domain.opening

import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate

/**
 * Ce que l'application retient de ses ouvertures, pour espacer ses messages. Rien de
 * personnel ; un effacement complet le vide.
 */
interface OpeningLedger {
    suspend fun read(): OpeningRecord

    suspend fun write(record: OpeningRecord)
}

/**
 * @property openings les ouvertures comptées ([OpeningRules.ABSENCE]).
 * @property lastSeenAt le dernier passage de l'accueil, d'où se mesure l'absence.
 * @property lastMessageAt l'ouverture du dernier message.
 * @property tipsShown les astuces déjà montrées, une fois chacune.
 * @property ratingClosed la demande d'avis ne reviendra plus.
 * @property ratingAfter l'ouverture avant laquelle elle ne revient pas, après « Plus
 *   tard ».
 * @property jokerAnnounced le dernier jour gelé déjà annoncé.
 * @property growthOffered le choix de ce qui pousse a été proposé.
 * @property versionSeen la dernière version (`versionCode`) dont les nouveautés ont été dites,
 *   ou qui s'est installée neuve. `null` : rien d'écrit encore (avant la 2.0.0, ou avant la
 *   première ouverture).
 */
data class OpeningRecord(
    val openings: Int = 0,
    val lastSeenAt: Instant? = null,
    val lastMessageAt: Int? = null,
    val tipsShown: Set<OpeningTip> = emptySet(),
    val ratingClosed: Boolean = false,
    val ratingAfter: Int = 0,
    val jokerAnnounced: LocalDate? = null,
    val growthOffered: Boolean = false,
    val versionSeen: Int? = null,
)

/**
 * Les astuces sont-elles allumées ? Par défaut oui. À part du registre : elles se règlent
 * de deux endroits.
 */
interface TipSettings {
    fun observe(): Flow<Boolean>

    suspend fun setEnabled(enabled: Boolean)
}
