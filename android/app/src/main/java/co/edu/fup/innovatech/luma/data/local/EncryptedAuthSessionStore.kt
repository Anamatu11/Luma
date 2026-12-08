package co.edu.fup.innovatech.luma.data.local

import android.content.Context
import co.edu.fup.innovatech.luma.domain.model.UserSession
import com.google.gson.Gson
import com.google.gson.JsonParseException
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.GeneralSecurityException
import net.openid.appauth.AuthState

internal data class PersistedAuthSession(
    val authStateJson: String,
    val userSession: UserSession?,
    val lastInteractionAtMillis: Long,
)

internal class EncryptedAuthSessionStore(context: Context) {
    private val appContext = context.applicationContext
    private val sessionFile = File(appContext.noBackupFilesDir, SESSION_FILE_NAME)
    private val temporaryFile = File(appContext.noBackupFilesDir, "$SESSION_FILE_NAME.tmp")
    private val gson = Gson()

    @Synchronized
    @Throws(IOException::class)
    fun read(): PersistedAuthSession? {
        if (!sessionFile.exists()) return null

        val plaintext = try {
            AesGcmBlob.decrypt(
                AndroidKeyStoreAesKey.getOrCreate(KEY_ALIAS),
                MAGIC,
                sessionFile.readBytes(),
            )
        } catch (error: GeneralSecurityException) {
            throw IOException("No fue posible descifrar la sesión guardada", error)
        }

        val persisted = try {
            gson.fromJson(String(plaintext, Charsets.UTF_8), PersistedAuthSession::class.java)
        } catch (error: JsonParseException) {
            throw IOException("El formato de la sesión guardada no es válido", error)
        }
        if (persisted == null || persisted.authStateJson.isBlank()) {
            throw IOException("La sesión guardada está incompleta")
        }
        return persisted
    }

    @Synchronized
    @Throws(IOException::class)
    fun save(
        authState: AuthState,
        userSession: UserSession?,
        lastInteractionAtMillis: Long,
    ) {
        val plaintext = gson.toJson(
            PersistedAuthSession(
                authState.jsonSerializeString(),
                userSession,
                lastInteractionAtMillis,
            ),
        ).toByteArray(Charsets.UTF_8)
        val encrypted = try {
            AesGcmBlob.encrypt(AndroidKeyStoreAesKey.getOrCreate(KEY_ALIAS), MAGIC, plaintext)
        } catch (error: GeneralSecurityException) {
            throw IOException("No fue posible cifrar la sesión", error)
        }

        var saved = false
        try {
            FileOutputStream(temporaryFile).use { output ->
                output.write(encrypted)
                output.fd.sync()
            }
            try {
                Files.move(
                    temporaryFile.toPath(),
                    sessionFile.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING,
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(
                    temporaryFile.toPath(),
                    sessionFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                )
            }
            saved = true
        } finally {
            if (!saved && temporaryFile.exists() && !temporaryFile.delete()) {
                throw IOException("No se pudo limpiar el archivo temporal de sesión")
            }
        }
    }

    @Synchronized
    @Throws(IOException::class)
    fun clear() {
        if (sessionFile.exists() && !sessionFile.delete()) {
            throw IOException("No se pudo borrar la sesión guardada")
        }
        if (temporaryFile.exists() && !temporaryFile.delete()) {
            throw IOException("No se pudo borrar el archivo temporal de sesión")
        }
    }

    private companion object {
        const val KEY_ALIAS = "luma-oidc-session-v1"
        const val SESSION_FILE_NAME = "luma-auth-session-v1.enc"
        val MAGIC = byteArrayOf(0x4c, 0x41, 0x53, 0x31)
    }
}
