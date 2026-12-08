package co.edu.fup.innovatech.luma

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import co.edu.fup.innovatech.luma.data.remote.AccessTokenProvider
import co.edu.fup.innovatech.luma.data.remote.LumaCasesHttpApi
import co.edu.fup.innovatech.luma.data.remote.LumaCasesRepository
import co.edu.fup.innovatech.luma.data.remote.RetrofitLumaCasesRepository
import co.edu.fup.innovatech.luma.dev.DevSessionGate
import co.edu.fup.innovatech.luma.domain.model.UserSession
import co.edu.fup.innovatech.luma.ui.LumaNavHost
import co.edu.fup.innovatech.luma.ui.theme.LumaTheme
import com.google.gson.Gson
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import net.openid.appauth.AppAuthConfiguration
import net.openid.appauth.AuthState
import net.openid.appauth.AuthorizationException
import net.openid.appauth.AuthorizationRequest
import net.openid.appauth.AuthorizationResponse
import net.openid.appauth.AuthorizationService
import net.openid.appauth.AuthorizationServiceConfiguration
import net.openid.appauth.CodeVerifierUtil
import net.openid.appauth.ResponseTypeValues
import net.openid.appauth.connectivity.ConnectionBuilder
import net.openid.appauth.connectivity.DefaultConnectionBuilder
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : ComponentActivity() {
    private lateinit var authorizationService: AuthorizationService
    private val isLocalDebugIssuer: Boolean
        get() {
            val issuer = Uri.parse(BuildConfig.LUMA_OIDC_ISSUER_URL)
            return BuildConfig.DEBUG &&
                issuer.scheme == "http" &&
                issuer.host == "localhost" &&
                issuer.port == 8080
        }
    private val authorizationConnectionBuilder: ConnectionBuilder by lazy {
        ConnectionBuilder { uri ->
            when {
                uri.scheme == "https" -> DefaultConnectionBuilder.INSTANCE.openConnection(uri)
                isLocalDebugIssuer &&
                    uri.scheme == "http" &&
                    uri.host == "localhost" &&
                    uri.port == 8080 -> {
                    (URL(uri.toString()).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 15_000
                        readTimeout = 10_000
                        instanceFollowRedirects = false
                    }
                }
                else -> throw IOException("Solo se permite HTTP para Keycloak local en debug")
            }
        }
    }
    private var authState = AuthState()
    private var authenticatedSession by mutableStateOf<UserSession?>(null)
    private var isAuthenticating by mutableStateOf(false)
    private var authenticationError by mutableStateOf<String?>(null)

    private val casesRepository: LumaCasesRepository? by lazy {
        val baseUrl = BuildConfig.LUMA_API_BASE_URL
        if (
            baseUrl.isBlank() ||
            !(baseUrl.startsWith("http://") || baseUrl.startsWith("https://")) ||
            !baseUrl.endsWith("/")
        ) {
            null
        } else {
            val api = Retrofit.Builder()
                .baseUrl(baseUrl)
                .addConverterFactory(GsonConverterFactory.create(Gson()))
                .build()
                .create(LumaCasesHttpApi::class.java)
            RetrofitLumaCasesRepository(api)
        }
    }

    private val accessTokenProvider = AccessTokenProvider {
        suspendCancellableCoroutine { continuation ->
            authState.performActionWithFreshTokens(authorizationService) { accessToken, _, error ->
                if (!continuation.isActive) return@performActionWithFreshTokens
                when {
                    error != null -> continuation.resumeWith(
                        Result.failure(IOException("No fue posible renovar la sesión", error)),
                    )
                    accessToken.isNullOrBlank() -> continuation.resumeWith(
                        Result.failure(IOException("No hay un token de acceso disponible")),
                    )
                    else -> continuation.resumeWith(Result.success(accessToken))
                }
            }
        }
    }

    private val authorizationLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val resultIntent = result.data
        if (resultIntent == null) {
            isAuthenticating = false
            authenticationError = "Inicio de sesión cancelado."
            return@registerForActivityResult
        }
        val response = AuthorizationResponse.fromIntent(resultIntent)
        val error = AuthorizationException.fromIntent(resultIntent)
        if (response == null) {
            isAuthenticating = false
            authenticationError = error?.localizedMessage ?: "Inicio de sesión cancelado."
            return@registerForActivityResult
        }

        authState.update(response, error)
        authorizationService.performTokenRequest(response.createTokenExchangeRequest()) {
                tokenResponse,
                tokenError,
            ->
            authState.update(tokenResponse, tokenError)
            val accessToken = tokenResponse?.accessToken
            if (tokenError != null || accessToken.isNullOrBlank()) {
                isAuthenticating = false
                authenticationError = tokenError?.localizedMessage
                    ?: "El proveedor no devolvió un token de acceso."
                return@performTokenRequest
            }
            validateLumaAccount(accessToken)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appAuthConfiguration = AppAuthConfiguration.Builder()
            .setConnectionBuilder(authorizationConnectionBuilder)
            .setSkipIssuerHttpsCheck(isLocalDebugIssuer)
            .build()
        authorizationService = AuthorizationService(this, appAuthConfiguration)
        setContent {
            LumaTheme {
                DevSessionGate(
                    authenticatedSession = authenticatedSession,
                    isAuthenticating = isAuthenticating,
                    authenticationError = authenticationError,
                    onSignIn = ::beginSignIn,
                    onSignOut = ::signOut,
                ) { session, isOidcAuthenticated ->
                    LumaNavHost(
                        session = session,
                        isOidcAuthenticated = isOidcAuthenticated,
                        isAuthenticating = isAuthenticating,
                        authenticationError = authenticationError,
                        onSignIn = ::beginSignIn,
                        onSignOut = ::signOut,
                        casesRepository = casesRepository,
                        accessTokenProvider = accessTokenProvider,
                    )
                }
            }
        }
    }

    private fun beginSignIn() {
        val issuer = BuildConfig.LUMA_OIDC_ISSUER_URL
        if (issuer.isBlank()) {
            authenticationError = "Configura el emisor OIDC para habilitar el inicio de sesión."
            return
        }
        if (casesRepository == null) {
            authenticationError = "Configura la URL del API para validar la cuenta de LUMA."
            return
        }

        isAuthenticating = true
        authenticationError = null
        AuthorizationServiceConfiguration.fetchFromIssuer(
            Uri.parse(issuer),
            { configuration, error ->
                if (configuration == null) {
                    isAuthenticating = false
                    authenticationError = error?.localizedMessage
                        ?: "No fue posible conectar con el proveedor de identidad."
                } else {
                    val codeVerifier = CodeVerifierUtil.generateRandomCodeVerifier()
                    val request = AuthorizationRequest.Builder(
                        configuration,
                        "luma-android",
                        ResponseTypeValues.CODE,
                        Uri.parse("co.edu.fup.innovatech.luma:/oauth2redirect"),
                    )
                        .setScope("openid profile")
                        .setCodeVerifier(
                            codeVerifier,
                            CodeVerifierUtil.deriveCodeVerifierChallenge(codeVerifier),
                            AuthorizationRequest.CODE_CHALLENGE_METHOD_S256,
                        )
                        .build()
                    authorizationLauncher.launch(
                        authorizationService.getAuthorizationRequestIntent(request),
                    )
                }
            },
            authorizationConnectionBuilder,
        )
    }

    private fun validateLumaAccount(accessToken: String) {
        val repository = casesRepository
        if (repository == null) {
            isAuthenticating = false
            authenticationError = "Configura la URL del API para validar la cuenta de LUMA."
            return
        }

        lifecycleScope.launch {
            try {
                authenticatedSession = repository.currentUser(accessToken)
                authenticationError = null
            } catch (error: HttpException) {
                authenticatedSession = null
                authenticationError = when (error.code()) {
                    401 -> "La sesión fue rechazada por el API. Inicia sesión de nuevo."
                    403 -> "La cuenta no está habilitada en LUMA. Solicita acceso al administrador."
                    else -> "El API respondió con un error (${error.code()})."
                }
            } catch (error: IOException) {
                authenticatedSession = null
                authenticationError = "No fue posible conectar con el API de LUMA."
            } finally {
                isAuthenticating = false
            }
        }
    }

    private fun signOut() {
        authState = AuthState()
        authenticatedSession = null
        authenticationError = null
        isAuthenticating = false
    }

    override fun onDestroy() {
        authorizationService.dispose()
        super.onDestroy()
    }
}
