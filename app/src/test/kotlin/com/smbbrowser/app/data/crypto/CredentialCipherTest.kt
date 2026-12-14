package com.smbbrowser.app.data.crypto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.fail
import org.junit.Test

class CredentialCipherTest {

    @Test
    fun encryptWith_emptyInputReturnsEmpty() {
        assertEquals("", CredentialCipher.encryptWith("") { error("should not invoke engine") })
    }

    @Test
    fun encryptWith_validEngineReturnsPrefixedCiphertext() {
        val result = CredentialCipher.encryptWith("s3cr3t!") { "enc:v1:ZmFrZUNpcGhlcg==" }
        assertEquals("enc:v1:ZmFrZUNpcGhlcg==", result)
        assertNotEquals("s3cr3t!", result)
    }

    @Test
    fun encryptWith_engineFailureThrowsInsteadOfPlaintextFallback() {
        try {
            CredentialCipher.encryptWith("my-nas-password") {
                throw SecurityException("AndroidKeyStore unavailable")
            }
            fail("Expected CredentialEncryptionException (fail-closed), never plaintext fallback")
        } catch (e: CredentialEncryptionException) {
            assertEquals("凭据加密失败，已拒绝明文落盘", e.message)
        }
    }

    @Test
    fun encryptWith_unprefixedOutputRejectedFailClosed() {
        try {
            CredentialCipher.encryptWith("my-nas-password") { "my-nas-password" }
            fail("Expected CredentialEncryptionException when output is not prefixed ciphertext")
        } catch (_: CredentialEncryptionException) {
            // Expected fail-closed behavior
        }
    }
}
