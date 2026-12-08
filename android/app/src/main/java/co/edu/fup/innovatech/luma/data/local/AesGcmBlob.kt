package co.edu.fup.innovatech.luma.data.local

import java.io.IOException
import java.nio.ByteBuffer
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal object AesGcmBlob {
    fun encrypt(key: SecretKey, magic: ByteArray, plaintext: ByteArray): ByteArray {
        require(magic.isNotEmpty())
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        cipher.updateAAD(magic)
        val iv = cipher.iv
        if (iv.size != IV_BYTES) throw IOException("Longitud de IV AES-GCM no válida")

        val ciphertext = cipher.doFinal(plaintext)
        return ByteBuffer.allocate(magic.size + iv.size + ciphertext.size)
            .put(magic)
            .put(iv)
            .put(ciphertext)
            .array()
    }

    fun decrypt(key: SecretKey, magic: ByteArray, blob: ByteArray): ByteArray {
        require(magic.isNotEmpty())
        if (blob.size < magic.size + IV_BYTES + TAG_BYTES) {
            throw IOException("Datos cifrados incompletos")
        }

        val buffer = ByteBuffer.wrap(blob)
        val actualMagic = ByteArray(magic.size)
        buffer.get(actualMagic)
        if (!actualMagic.contentEquals(magic)) {
            throw IOException("Formato de datos cifrados no reconocido")
        }

        val iv = ByteArray(IV_BYTES)
        buffer.get(iv)
        val ciphertext = ByteArray(buffer.remaining())
        buffer.get(ciphertext)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(magic)
        return cipher.doFinal(ciphertext)
    }

    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private const val TAG_BYTES = TAG_BITS / 8
}
