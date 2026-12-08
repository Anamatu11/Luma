package co.edu.fup.innovatech.luma.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class EncryptedFileStore(context: Context) {
    private val appContext = context.applicationContext
    private val directory = File(appContext.noBackupFilesDir, "cases")

    fun encrypt(name: String, plaintext: ByteArray): String =
        ByteArrayInputStream(plaintext).use { encrypt(name, it) }

    fun encrypt(name: String, plaintext: InputStream): String {
        require(FILE_NAME.matches(name)) { "El nombre del archivo no es válido" }
        if (!directory.exists() && !directory.mkdirs()) {
            throw IOException("No se pudo crear el directorio cifrado")
        }

        val destination = File(directory, "$name.enc")
        if (destination.exists()) throw IOException("El archivo cifrado ya existe")
        val temporary = File(directory, "$name.tmp")
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        var completed = false
        try {
            FileOutputStream(temporary).use { output ->
                output.write(MAGIC)
                output.write(cipher.iv)
                val buffer = ByteArray(COPY_BUFFER_SIZE)
                while (true) {
                    val count = plaintext.read(buffer)
                    if (count < 0) break
                    cipher.update(buffer, 0, count)?.let { output.write(it) }
                }
                output.write(cipher.doFinal())
            }
            if (!temporary.renameTo(destination)) {
                throw IOException("No se pudo guardar el archivo cifrado")
            }
            completed = true
            return destination.absolutePath
        } finally {
            if (!completed && temporary.exists()) temporary.delete()
        }
    }

    fun decrypt(path: String): ByteArray {
        val encryptedFile = ownedFile(path)
        DataInputStream(FileInputStream(encryptedFile)).use { input ->
            val magic = ByteArray(MAGIC.size)
            input.readFully(magic)
            if (!magic.contentEquals(MAGIC)) {
                throw IOException("Formato de archivo cifrado no reconocido")
            }
            val iv = ByteArray(IV_BYTES)
            input.readFully(iv)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, iv))
            val ciphertext = ByteArrayOutputStream().use { buffer ->
                input.copyTo(buffer)
                buffer.toByteArray()
            }
            return cipher.doFinal(ciphertext)
        }
    }

    fun delete(path: String) {
        val file = ownedFile(path)
        if (file.exists() && !file.delete()) throw IOException("No se pudo borrar el archivo cifrado")
    }

    private fun ownedFile(path: String): File {
        val file = File(path).canonicalFile
        if (file.parentFile != directory.canonicalFile) {
            throw SecurityException("La ruta no pertenece al almacenamiento cifrado")
        }
        return file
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

    private companion object {
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val KEY_ALIAS = "luma-case-files-v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
        const val COPY_BUFFER_SIZE = 8 * 1024
        val MAGIC = byteArrayOf(0x4c, 0x46, 0x31, 0x00)
        val FILE_NAME = Regex("[A-Za-z0-9_-]+")
    }
}
