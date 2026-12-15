package co.edu.fup.innovatech.luma.data.remote

import android.content.Context
import co.edu.fup.innovatech.luma.data.local.EncryptedAuthSessionStore
import co.edu.fup.innovatech.luma.data.local.SessionInactivityPolicy
import kotlinx.coroutines.suspendCancellableCoroutine
import net.openid.appauth.AuthState
import net.openid.appauth.AuthorizationService
import org.json.JSONException
import java.io.IOException

/** Cuenta autenticada y token vigente para llamar a la API desde segundo plano. */
internal data class StoredSessionToken(val userId: String, val accessToken: String)

/** No hay una sesión OIDC vigente: se espera a que el usuario vuelva a iniciar sesión. */
internal class NoActiveSessionException(message: String) : IOException(message)

/**
 * Obtiene un token de la sesión cifrada que guarda la pantalla de inicio de sesión, renovándolo si
 * hace falta. Respeta el cierre por inactividad: una sesión vencida no se usa.
 */
internal class StoredSessionTokens(context: Context) {
    private val appContext = context.applicationContext
    private val store = EncryptedAuthSessionStore(appContext)

    suspend fun fresh(): StoredSessionToken {
        val persisted = store.read() ?: throw NoActiveSessionException("No hay una sesión guardada")
        val session = persisted.userSession
            ?: throw NoActiveSessionException("La sesión guardada no tiene una cuenta de LUMA")
        if (SessionInactivityPolicy.hasExpired(persisted.lastInteractionAtMillis, System.currentTimeMillis())) {
            throw NoActiveSessionException("La sesión se cerró por inactividad")
        }
        val authState = try {
            AuthState.jsonDeserialize(persisted.authStateJson)
        } catch (error: JSONException) {
            throw NoActiveSessionException("La sesión guardada no es válida")
        }

        val service = AuthorizationService(appContext, LumaAuthConfig.appAuthConfiguration())
        try {
            val accessToken = suspendCancellableCoroutine { continuation ->
                authState.performActionWithFreshTokens(service) { token, _, error ->
                    if (!continuation.isActive) return@performActionWithFreshTokens
                    when {
                        error != null -> continuation.resumeWith(
                            Result.failure(IOException("No fue posible renovar la sesión", error)),
                        )
                        token.isNullOrBlank() -> continuation.resumeWith(
                            Result.failure(NoActiveSessionException("No hay un token de acceso disponible")),
                        )
                        else -> continuation.resumeWith(Result.success(token))
                    }
                }
            }
            // Guarda los tokens renovados sin cambiar la última interacción del usuario.
            store.save(authState, session, persisted.lastInteractionAtMillis)
            return StoredSessionToken(session.userId, accessToken)
        } finally {
            service.dispose()
        }
    }
}
