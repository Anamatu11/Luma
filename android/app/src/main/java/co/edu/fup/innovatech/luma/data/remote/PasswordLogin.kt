package co.edu.fup.innovatech.luma.data.remote

import android.net.Uri
import kotlinx.coroutines.suspendCancellableCoroutine
import net.openid.appauth.AuthState
import net.openid.appauth.AuthorizationException
import net.openid.appauth.AuthorizationService
import net.openid.appauth.AuthorizationServiceConfiguration
import net.openid.appauth.GrantTypeValues
import net.openid.appauth.TokenRequest
import net.openid.appauth.TokenResponse
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Inicio de sesión nativo contra Keycloak (OAuth 2.0 "Resource Owner Password Credentials",
 * RFC 6749 §4.3), sin abrir el navegador.
 *
 * Decisión de seguridad documentada en `docs/arquitectura/seguridad_inicio_sesion.md`. Resumen:
 * - La contraseña solo viaja en el cuerpo de una petición POST al endpoint de tokens de Keycloak;
 *   nunca se guarda, ni se registra en logs, ni se envía al API de LUMA.
 * - En release solo se permite HTTPS (ver [LumaAuthConfig.connectionBuilder]).
 * - AppAuth valida el ID token (firma de emisor, audiencia y vigencia) como en el flujo anterior.
 * - Keycloak sigue siendo la única autoridad: bloqueo por fuerza bruta, política de contraseñas y
 *   cuentas deshabilitadas se aplican en el servidor.
 *
 * AppAuth no ofrece renovación para este flujo: `AuthState.performActionWithFreshTokens` exige una
 * respuesta de autorización del navegador y lanzaría una excepción. Por eso la renovación se hace
 * aquí con [freshAccessToken], usando el mismo cliente HTTP y la misma validación de AppAuth.
 */
internal object PasswordLogin {
    const val CLIENT_ID = "luma-android"
    private const val PASSWORD_GRANT = "password"
    private const val SCOPE = "openid profile offline_access"

    /** Límites razonables para evitar entradas desmedidas; Keycloak aplica sus propias reglas. */
    const val MAX_USERNAME_LENGTH = 100
    const val MAX_PASSWORD_LENGTH = 256

    suspend fun discover(issuer: String): AuthorizationServiceConfiguration =
        suspendCancellableCoroutine { continuation ->
            AuthorizationServiceConfiguration.fetchFromIssuer(
                Uri.parse(issuer),
                { configuration, error ->
                    if (!continuation.isActive) return@fetchFromIssuer
                    if (configuration != null) {
                        continuation.resume(configuration)
                    } else {
                        continuation.resumeWithException(
                            LoginException(LoginFailure.IDENTITY_PROVIDER_UNREACHABLE, error),
                        )
                    }
                },
                LumaAuthConfig.connectionBuilder,
            )
        }

    /**
     * Cambia usuario y contraseña por tokens. Devuelve un [AuthState] nuevo que guarda la
     * configuración del emisor, necesaria para renovar los tokens más adelante.
     */
    suspend fun signIn(
        service: AuthorizationService,
        configuration: AuthorizationServiceConfiguration,
        username: String,
        password: String,
    ): AuthState {
        val request = TokenRequest.Builder(configuration, CLIENT_ID)
            .setGrantType(PASSWORD_GRANT)
            .setScope(SCOPE)
            .setAdditionalParameters(mapOf("username" to username, "password" to password))
            .build()
        val authState = AuthState(configuration)
        val response = try {
            performTokenRequest(service, request)
        } catch (error: AuthorizationException) {
            throw LoginException(classify(error), error)
        }
        authState.update(response, null)
        return authState
    }

    /**
     * Devuelve un access token vigente; si vence en menos de un minuto lo renueva con el refresh
     * token y actualiza [authState]. Quien llama debe guardar el estado actualizado.
     */
    suspend fun freshAccessToken(service: AuthorizationService, authState: AuthState): String {
        val current = authState.accessToken
        if (!authState.needsTokenRefresh && !current.isNullOrBlank()) return current

        val refreshToken = authState.refreshToken
            ?: throw NoActiveSessionException("No hay un refresh token para renovar la sesión")
        val configuration = authState.authorizationServiceConfiguration
            ?: throw NoActiveSessionException("La sesión guardada no tiene la configuración del emisor")
        val request = TokenRequest.Builder(configuration, CLIENT_ID)
            .setGrantType(GrantTypeValues.REFRESH_TOKEN)
            .setRefreshToken(refreshToken)
            .build()
        val response = try {
            performTokenRequest(service, request)
        } catch (error: AuthorizationException) {
            if (error.type == AuthorizationException.TYPE_OAUTH_TOKEN_ERROR) {
                // invalid_grant: Keycloak cerró o revocó la sesión; hay que iniciar sesión otra vez.
                throw NoActiveSessionException("Keycloak rechazó la renovación de la sesión")
            }
            throw IOException("No fue posible renovar la sesión", error)
        }
        authState.update(response, null)
        return authState.accessToken
            ?: throw NoActiveSessionException("No hay un token de acceso disponible")
    }

    private suspend fun performTokenRequest(
        service: AuthorizationService,
        request: TokenRequest,
    ): TokenResponse = suspendCancellableCoroutine { continuation ->
        service.performTokenRequest(request) { response, error ->
            if (!continuation.isActive) return@performTokenRequest
            when {
                response != null -> continuation.resume(response)
                error != null -> continuation.resumeWithException(error)
                else -> continuation.resumeWithException(
                    AuthorizationException.GeneralErrors.SERVER_ERROR,
                )
            }
        }
    }

    private fun classify(error: AuthorizationException): LoginFailure = classifyLoginError(
        type = error.type,
        oauthError = error.error,
        isNetworkError = error.type == AuthorizationException.TYPE_GENERAL_ERROR &&
            error.code == AuthorizationException.GeneralErrors.NETWORK_ERROR.code,
        isIdTokenError = error.type == AuthorizationException.TYPE_GENERAL_ERROR &&
            (
                error.code == AuthorizationException.GeneralErrors.ID_TOKEN_VALIDATION_ERROR.code ||
                    error.code == AuthorizationException.GeneralErrors.ID_TOKEN_PARSING_ERROR.code
                ),
    )
}

/** Causas de un inicio de sesión fallido, con mensajes que no revelan si la cuenta existe. */
internal enum class LoginFailure {
    /** Usuario o contraseña incorrectos, cuenta deshabilitada o bloqueada temporalmente. */
    INVALID_CREDENTIALS,

    /** El cliente `luma-android` no tiene habilitado el inicio directo en Keycloak. */
    DIRECT_LOGIN_DISABLED,

    /** No hay red o Keycloak no responde. */
    IDENTITY_PROVIDER_UNREACHABLE,

    /** El ID token no pasó la validación (p. ej. la hora del celular está muy desfasada). */
    TOKEN_VALIDATION,

    UNEXPECTED,
}

internal class LoginException(val failure: LoginFailure, cause: Throwable? = null) :
    IOException(failure.name, cause)

/**
 * Traduce el error de Keycloak a una [LoginFailure]. Keycloak responde `invalid_grant` tanto para
 * una contraseña incorrecta como para una cuenta inexistente, deshabilitada, bloqueada o con
 * acciones pendientes; la app muestra el mismo mensaje para no dar pistas a un atacante.
 */
internal fun classifyLoginError(
    type: Int,
    oauthError: String?,
    isNetworkError: Boolean,
    isIdTokenError: Boolean,
): LoginFailure = when {
    isNetworkError -> LoginFailure.IDENTITY_PROVIDER_UNREACHABLE
    isIdTokenError -> LoginFailure.TOKEN_VALIDATION
    type == AuthorizationException.TYPE_OAUTH_TOKEN_ERROR -> when (oauthError) {
        "invalid_grant" -> LoginFailure.INVALID_CREDENTIALS
        "unauthorized_client", "unsupported_grant_type" -> LoginFailure.DIRECT_LOGIN_DISABLED
        else -> LoginFailure.UNEXPECTED
    }
    else -> LoginFailure.UNEXPECTED
}
