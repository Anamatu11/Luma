package co.edu.fup.innovatech.luma.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal class DatabasePassphraseStore(context: Context) {
    private val appContext = context.applicationContext
    private val wrappedPassphraseFile = File(appContext.noBackupFilesDir, "luma-db-passphrase")

    @Synchronized
    fun getOrCreate(): ByteArray {
        if (wrappedPassphraseFile.exists()) return unwrap(wrappedPassphraseFile.readBytes())

        if (appContext.getDatabasePath(DATABASE_NAME).exists()) {
            throw IllegalStateException("Falta la llave local de la base de datos cifrada")
        }

        val randomPassphrase = ByteArray(32)
        SecureRandom().nextBytes(randomPassphrase)
        val passphrase = Base64.encodeToString(randomPassphrase, Base64.NO_WRAP)
            .toByteArray(Charsets.UTF_8)
        randomPassphrase.fill(0)

        val wrapped = wrap(passphrase)
        val temporaryFile = File(wrappedPassphraseFile.parentFile, "${wrappedPassphraseFile.name}.tmp")
        try {
            FileOutputStream(temporaryFile).use { it.write(wrapped) }
            if (!temporaryFile.renameTo(wrappedPassphraseFile)) {
                throw IOException("No se pudo guardar la llave local de la base de datos")
            }
        } finally {
            if (temporaryFile.exists()) temporaryFile.delete()
        }
        return passphrase
    }

    private fun wrap(passphrase: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val iv = cipher.iv
        return ByteBuffer.allocate(MAGIC.size + iv.size + passphrase.size + TAG_BYTES)
            .put(MAGIC)
            .put(iv)
            .put(cipher.doFinal(passphrase))
            .array()
    }

    private fun unwrap(wrapped: ByteArray): ByteArray {
        if (wrapped.size < MAGIC.size + IV_BYTES + TAG_BYTES) {
            throw IOException("La llave local de la base de datos está dañada")
        }
        val buffer = ByteBuffer.wrap(wrapped)
        val magic = ByteArray(MAGIC.size)
        buffer.get(magic)
        if (!magic.contentEquals(MAGIC)) {
            throw IOException("Formato de llave local de base de datos no reconocido")
        }
        val iv = ByteArray(IV_BYTES)
        buffer.get(iv)
        val ciphertext = ByteArray(buffer.remaining())
        buffer.get(ciphertext)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    companion object {
        const val DATABASE_NAME = "luma-cases.db"
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val KEY_ALIAS = "luma-db-passphrase-wrap-v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
        const val TAG_BYTES = TAG_BITS / 8
        val MAGIC = byteArrayOf(0x4c, 0x44, 0x42, 0x31)
    }
}
