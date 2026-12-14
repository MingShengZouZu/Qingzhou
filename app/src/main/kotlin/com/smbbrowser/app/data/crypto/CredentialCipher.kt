package com.smbbrowser.app.data.crypto

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class CredentialEncryptionException(message: String, cause: Throwable? = null) :
    IllegalStateException(message, cause)

object CredentialCipher {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "smb_browser_cred_aes_key"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_LENGTH_BITS = 128
    private const val PREFIX = "enc:v1:"

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    /**
     * Fail-closed credential encryption: never falls back to persisting plaintext
     * when Android Keystore is unavailable or throws an error.
     */
    fun encrypt(plainText: String): String {
        if (plainText.isEmpty()) return ""
        return encryptWith(plainText) { rawBytes ->
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val encrypted = cipher.doFinal(rawBytes)
            val combined = ByteArray(1 + iv.size + encrypted.size)
            combined[0] = iv.size.toByte()
            System.arraycopy(iv, 0, combined, 1, iv.size)
            System.arraycopy(encrypted, 0, combined, 1 + iv.size, encrypted.size)
            PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
        }
    }

    internal fun encryptWith(plainText: String, engine: (ByteArray) -> String): String {
        if (plainText.isEmpty()) return ""
        val encoded = runCatching { engine(plainText.toByteArray(Charsets.UTF_8)) }.getOrElse { cause ->
            throw (cause as? CredentialEncryptionException)
                ?: CredentialEncryptionException("凭据加密失败，已拒绝明文落盘", cause)
        }
        if (!encoded.startsWith(PREFIX) || encoded.length <= PREFIX.length) {
            throw CredentialEncryptionException("凭据加密输出格式异常，已拒绝明文落盘")
        }
        return encoded
    }

    fun isEncrypted(stored: String): Boolean = stored.startsWith(PREFIX)

    fun decryptResult(stored: String): Result<String> {
        if (stored.isEmpty() || !stored.startsWith(PREFIX)) return Result.success(stored)
        return runCatching {
            val raw = Base64.decode(stored.removePrefix(PREFIX), Base64.NO_WRAP)
            val ivLen = raw[0].toInt() and 0xFF
            val iv = raw.copyOfRange(1, 1 + ivLen)
            val cipherBytes = raw.copyOfRange(1 + ivLen, raw.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }
    }

    fun decrypt(stored: String): String = decryptResult(stored).getOrDefault("")
}
