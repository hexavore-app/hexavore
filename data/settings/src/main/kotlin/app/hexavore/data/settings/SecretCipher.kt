package app.hexavore.data.settings

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Chiffrer et déchiffrer un secret. Séparé pour éprouver les règles du stockage sans
 * dépendre de l'algorithme.
 */
internal interface SecretCipher {
    fun encrypt(plain: String): String

    /** `null` quand le texte ne se déchiffre pas — voir [KeystoreCipher.decrypt]. */
    fun decrypt(encoded: String): String?
}

/**
 * AES-256-GCM avec une clé générée dans le Keystore d'Android, sans
 * `EncryptedSharedPreferences` (`androidx.security:security-crypto` est déprécié). Le
 * vecteur d'initialisation est préfixé au chiffré.
 */
internal class KeystoreCipher(private val alias: String = KEY_ALIAS) : SecretCipher {
    override fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        return Base64.getEncoder().encodeToString(cipher.iv + cipher.doFinal(plain.toByteArray()))
    }

    /**
     * `null` si le chiffré ne s'ouvre plus : la clé du Keystore disparaît (restauration sur
     * un autre appareil, verrouillage retiré). Cela se lit « aucune clé enregistrée ».
     */
    override fun decrypt(encoded: String): String? = runCatching {
        val bytes = Base64.getDecoder().decode(encoded)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES))
        cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES).decodeToString()
    }.getOrNull()

    /**
     * La clé du trousseau, créée au premier usage, sans `setUserAuthenticationRequired` (un
     * déverrouillage à chaque analyse).
     */
    private fun secretKey(): SecretKey {
        val store = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (store.getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE).apply {
            init(
                KeyGenParameterSpec
                    .Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(KEY_BITS)
                    .build(),
            )
        }.generateKey()
    }
}

private const val ANDROID_KEYSTORE = "AndroidKeyStore"
private const val KEY_ALIAS = "hexavore.ai.secrets"
private const val TRANSFORMATION = "AES/GCM/NoPadding"

/** Longueur du vecteur d'initialisation de GCM, en octets. Douze, par convention. */
private const val IV_BYTES = 12
private const val TAG_BITS = 128
private const val KEY_BITS = 256
