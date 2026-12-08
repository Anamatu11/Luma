package co.edu.fup.innovatech.luma.data.local

import java.io.IOException
import java.security.GeneralSecurityException
import javax.crypto.spec.SecretKeySpec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class AesGcmBlobTest {
    @Test
    fun encryptsAndDecryptsPayload() {
        val plaintext = "auth-state".toByteArray()
        val encrypted = AesGcmBlob.encrypt(key, magic, plaintext)

        assertArrayEquals(plaintext, AesGcmBlob.decrypt(key, magic, encrypted))
    }

    @Test
    fun rejectsModifiedCiphertext() {
        val encrypted = AesGcmBlob.encrypt(key, magic, "auth-state".toByteArray())
        encrypted[encrypted.lastIndex] = (encrypted.last().toInt() xor 1).toByte()

        assertThrows(GeneralSecurityException::class.java) {
            AesGcmBlob.decrypt(key, magic, encrypted)
        }
    }

    @Test
    fun rejectsUnknownBlobFormat() {
        val encrypted = AesGcmBlob.encrypt(key, magic, "auth-state".toByteArray())
        encrypted[0] = 0

        assertThrows(IOException::class.java) {
            AesGcmBlob.decrypt(key, magic, encrypted)
        }
    }

    private companion object {
        val key = SecretKeySpec(ByteArray(32) { it.toByte() }, "AES")
        val magic = byteArrayOf(0x4c, 0x41, 0x53, 0x31)
    }
}
