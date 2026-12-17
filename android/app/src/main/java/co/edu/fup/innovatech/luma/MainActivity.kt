package co.edu.fup.innovatech.luma

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import co.edu.fup.innovatech.luma.data.local.EncryptedAuthSessionStore
import co.edu.fup.innovatech.luma.data.local.SessionInactivityPolicy
import co.edu.fup.innovatech.luma.data.remote.AccessTokenProvider
import co.edu.fup.innovatech.luma.data.remote.LoginException
import co.edu.fup.innovatech.luma.data.remote.LoginFailure
import co.edu.fup.innovatech.luma.data.remote.LumaAuthConfig
import co.edu.fup.innovatech.luma.data.remote.PasswordLogin
import co.edu.fup.innovatech.luma.sync.CaseSyncWorker
import co.edu.fup.innovatech.luma.data.remote.LumaCasesHttpApi
import co.edu.fup.innovatech.luma.data.remote.LumaCasesRepository
import co.edu.fup.innovatech.luma.data.remote.RetrofitLumaCasesRepository
import co.edu.fup.innovatech.luma.data.remote.review.ClinicalReviewRepository
import co.edu.fup.innovatech.luma.data.remote.review.RetrofitClinicalReviewRepository
import co.edu.fup.innovatech.luma.dev.DevSessionGate
import co.edu.fup.innovatech.luma.domain.model.UserSession
import co.edu.fup.innovatech.luma.ui.LumaNavHost
import co.edu.fup.innovatech.luma.ui.i18n.AppLanguage
import co.edu.fup.innovatech.luma.ui.theme.LumaTheme
import com.google.gson.Gson
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import net.openid.appauth.AuthState
import net.openid.appauth.AuthorizationService
import org.json.JSONException
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException

class MainActivity : ComponentActivity() {
    private lateinit var authorizationService: AuthorizationService
    private val authSessionStore by lazy { EncryptedAuthSessionStore(this) }
    private val inactivityHandler = Handler(Looper.getMainLooper())
    private val inactivityLogoutRunnable = Runnable { expireSessionForInactivity() }
    private var authState = AuthState()
    private var authenticatedSession by mutableStateOf<UserSession?>(null)
    private var isAuthenticating by mutableStateOf(false)
    private var authenticationError by mutableStateOf<String?>(null)
    private var lastUserInteractionAtMillis = 0L
    private val tokenRefreshLock = Mutex()
    private var consecutiveLoginFailures = 0
    private var loginBlockedUntilMillis = 0L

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
        if (authenticatedSession == null) {
            throw IOException("Los perfiles de prueba no autorizan llamadas autenticadas")
        }
        // Un solo refresco a la vez: dos pantallas no deben gastar el mismo refresh token.
        tokenRefreshLock.withLock {
            val accessToken = PasswordLogin.freshAccessToken(authorizationService, authState)
            try {
                authSessionStore.save(authState, authenticatedSession, lastUserInteractionAtMillis)
            } catch (storageError: IOException) {
                throw IOException("No se pudo guardar la sesión cifrada", storageError)
            }
            accessToken
        }
    }

    private val reviewRepository: ClinicalReviewRepository by lazy {
        RetrofitClinicalReviewRepository.createOrDefault(
            baseUrl = BuildConfig.LUMA_API_BASE_URL,
            accessTokenProvider = accessTokenProvider,
            isAuthenticatedProvider = { authenticatedSession != null },
        )
    }

    override fun attachBaseContext(newBase: Context) {
        // Aplica el idioma elegido en el inicio de sesión (español o inglés) a toda la app.
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        restoreAuthSession()
        authorizationService = AuthorizationService(this, LumaAuthConfig.appAuthConfiguration())
        setContent {
            LumaTheme {
                DevSessionGate(
                    authenticatedSession = authenticatedSession,
                    isAuthenticating = isAuthenticating,
                    authenticationError = authenticationError,
                    onPasswordSignIn = ::signInWithPassword,
                    onSignOut = ::signOut,
                ) { session, isOidcAuthenticated, requestSignIn ->
                    LumaNavHost(
                        session = session,
                        isOidcAuthenticated = isOidcAuthenticated,
                        isAuthenticating = isAuthenticating,
                        authenticationError = authenticationError,
                        onSignIn = requestSignIn,
                        onPasswordSignIn = ::signInWithPassword,
                        onSignOut = ::signOut,
                        casesRepository = casesRepository,
                        accessTokenProvider = accessTokenProvider,
                        reviewRepository = reviewRepository,
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (isAuthenticating || authenticatedSession == null) return
        val now = System.currentTimeMillis()
        if (SessionInactivityPolicy.hasExpired(lastUserInteractionAtMillis, now)) {
            expireSessionForInactivity()
            return
        }
        lastUserInteractionAtMillis = now
        persistCurrentSession()
        scheduleInactivityLogout()
        // Envía los casos que quedaron pendientes mientras no había conexión o sesión.
        CaseSyncWorker.schedule(this)
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        if (authenticatedSession != null && !isAuthenticating) {
            lastUserInteractionAtMillis = System.currentTimeMillis()
            scheduleInactivityLogout()
        }
    }

    override fun onStop() {
        super.onStop()
        if (authenticatedSession != null && !isAuthenticating) {
            persistCurrentSession()
        }
    }

    /**
     * Inicio de sesión nativo con usuario y contraseña (ver [PasswordLogin]). Además del bloqueo por
     * fuerza bruta de Keycloak, la app espera unos segundos tras varios intentos fallidos seguidos.
     */
    private fun signInWithPassword(username: String, password: String) {
        if (isAuthenticating) return
        val issuer = BuildConfig.LUMA_OIDC_ISSUER_URL
        if (issuer.isBlank()) {
            authenticationError = getString(R.string.auth_error_issuer_not_configured)
            return
        }
        if (casesRepository == null) {
            authenticationError = getString(R.string.auth_error_api_not_configured)
            return
        }
        val now = System.currentTimeMillis()
        if (now < loginBlockedUntilMillis) {
            val seconds = ((loginBlockedUntilMillis - now + 999) / 1000).toInt()
            authenticationError = getString(R.string.auth_error_too_many_attempts, seconds)
            return
        }

        isAuthenticating = true
        lastUserInteractionAtMillis = now
        inactivityHandler.removeCallbacks(inactivityLogoutRunnable)
        authenticationError = null
        lifecycleScope.launch {
            try {
                val configuration = PasswordLogin.discover(issuer)
                val newState = PasswordLogin.signIn(authorizationService, configuration, username, password)
                val accessToken = newState.accessToken
                if (accessToken.isNullOrBlank()) {
                    isAuthenticating = false
                    authenticationError = getString(R.string.auth_error_unexpected)
                    return@launch
                }
                consecutiveLoginFailures = 0
                authState = newState
                validateLumaAccount(accessToken)
            } catch (error: LoginException) {
                isAuthenticating = false
                if (error.failure == LoginFailure.INVALID_CREDENTIALS) registerLoginFailure()
                authenticationError = when (error.failure) {
                    LoginFailure.INVALID_CREDENTIALS -> getString(R.string.auth_error_invalid_credentials)
                    LoginFailure.DIRECT_LOGIN_DISABLED -> getString(R.string.auth_error_direct_login_disabled)
                    LoginFailure.IDENTITY_PROVIDER_UNREACHABLE -> getString(R.string.auth_error_unreachable)
                    LoginFailure.TOKEN_VALIDATION -> getString(R.string.auth_error_token_validation)
                    LoginFailure.UNEXPECTED -> getString(R.string.auth_error_unexpected)
                }
            }
        }
    }

    private fun registerLoginFailure() {
        consecutiveLoginFailures++
        if (consecutiveLoginFailures >= MAX_LOGIN_FAILURES_BEFORE_PAUSE) {
            loginBlockedUntilMillis = System.currentTimeMillis() + LOGIN_PAUSE_MILLIS
            consecutiveLoginFailures = 0
        }
    }

    private fun validateLumaAccount(accessToken: String) {
        val repository = casesRepository
        if (repository == null) {
            isAuthenticating = false
            authenticationError = getString(R.string.auth_error_api_not_configured)
            return
        }

        lifecycleScope.launch {
            try {
                val session = repository.currentUser(accessToken)
                lastUserInteractionAtMillis = System.currentTimeMillis()
                try {
                    authSessionStore.save(authState, session, lastUserInteractionAtMillis)
                } catch (storageError: IOException) {
                    authenticatedSession = null
                    authenticationError = getString(R.string.auth_error_save_session)
                    return@launch
                }
                authenticatedSession = session
                authenticationError = null
                CaseSyncWorker.schedule(this@MainActivity)
            } catch (error: HttpException) {
                authenticatedSession = null
                authenticationError = when (error.code()) {
                    401 -> getString(R.string.auth_error_api_rejected)
                    403 -> getString(R.string.auth_error_account_not_enabled)
                    else -> getString(R.string.auth_error_api_http, error.code())
                }
            } catch (error: IOException) {
                authenticatedSession = null
                authenticationError = getString(R.string.auth_error_api_unreachable)
            } finally {
                isAuthenticating = false
                if (authenticatedSession != null) {
                    scheduleInactivityLogout()
                } else {
                    // La cuenta no quedó habilitada: no se conservan sus tokens en memoria.
                    authState = AuthState()
                }
            }
        }
    }

    private fun restoreAuthSession() {
        val persisted = try {
            authSessionStore.read()
        } catch (error: IOException) {
            authenticationError = getString(R.string.auth_error_restore_session)
            return
        }
        if (persisted == null) return
        if (
            persisted.userSession != null &&
            SessionInactivityPolicy.hasExpired(
                persisted.lastInteractionAtMillis,
                System.currentTimeMillis(),
            )
        ) {
            try {
                authSessionStore.clear()
                authenticationError = getString(R.string.auth_error_inactivity)
            } catch (error: IOException) {
                authenticationError = getString(R.string.auth_error_clear_expired)
            }
            return
        }

        try {
            authState = AuthState.jsonDeserialize(persisted.authStateJson)
            authenticatedSession = persisted.userSession
            lastUserInteractionAtMillis = persisted.lastInteractionAtMillis
        } catch (error: JSONException) {
            authenticationError = getString(R.string.auth_error_invalid_saved_session)
        }
    }

    private fun scheduleInactivityLogout() {
        inactivityHandler.removeCallbacks(inactivityLogoutRunnable)
        if (authenticatedSession == null || isAuthenticating) return

        val now = System.currentTimeMillis()
        if (SessionInactivityPolicy.hasExpired(lastUserInteractionAtMillis, now)) {
            expireSessionForInactivity()
        } else {
            val remaining = SessionInactivityPolicy.TIMEOUT_MILLIS -
                (now - lastUserInteractionAtMillis)
            inactivityHandler.postDelayed(inactivityLogoutRunnable, remaining)
        }
    }

    private fun expireSessionForInactivity() {
        if (authenticatedSession == null || isAuthenticating) return
        if (
            !SessionInactivityPolicy.hasExpired(
                lastUserInteractionAtMillis,
                System.currentTimeMillis(),
            )
        ) {
            scheduleInactivityLogout()
            return
        }

        signOut()
        if (authenticatedSession == null) {
            authenticationError = getString(R.string.auth_error_inactivity)
        }
    }

    private fun persistCurrentSession() {
        try {
            authSessionStore.save(
                authState,
                authenticatedSession,
                lastUserInteractionAtMillis,
            )
        } catch (error: IOException) {
            authenticationError = getString(R.string.auth_error_save_encrypted)
        }
    }

    private fun signOut() {
        inactivityHandler.removeCallbacks(inactivityLogoutRunnable)
        try {
            authSessionStore.clear()
        } catch (error: IOException) {
            authenticationError = getString(R.string.auth_error_clear_session)
            if (authenticatedSession != null) {
                inactivityHandler.postDelayed(inactivityLogoutRunnable, SIGN_OUT_RETRY_MILLIS)
            }
            return
        }
        authState = AuthState()
        authenticatedSession = null
        authenticationError = null
        isAuthenticating = false
    }

    override fun onDestroy() {
        inactivityHandler.removeCallbacks(inactivityLogoutRunnable)
        authorizationService.dispose()
        super.onDestroy()
    }

    private companion object {
        const val SIGN_OUT_RETRY_MILLIS = 60 * 1000L
        const val MAX_LOGIN_FAILURES_BEFORE_PAUSE = 5
        const val LOGIN_PAUSE_MILLIS = 30 * 1000L
    }
}
