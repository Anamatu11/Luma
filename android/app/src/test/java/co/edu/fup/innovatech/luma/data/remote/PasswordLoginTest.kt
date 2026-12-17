package co.edu.fup.innovatech.luma.data.remote

import co.edu.fup.innovatech.luma.ui.i18n.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class PasswordLoginTest {
    private val tokenError = 2 // AuthorizationException.TYPE_OAUTH_TOKEN_ERROR
    private val generalError = 0 // AuthorizationException.TYPE_GENERAL_ERROR

    private fun classify(
        type: Int = tokenError,
        oauthError: String? = null,
        network: Boolean = false,
        idToken: Boolean = false,
    ) = classifyLoginError(type, oauthError, network, idToken)

    @Test
    fun wrongPasswordAndUnknownUserGetTheSameMessage() {
        // Keycloak responde invalid_grant para ambos casos (y para cuentas bloqueadas o
        // deshabilitadas): la app no debe revelar cuál fue.
        assertEquals(LoginFailure.INVALID_CREDENTIALS, classify(oauthError = "invalid_grant"))
    }

    @Test
    fun clientWithoutDirectLoginIsReportedForTheAdministrator() {
        assertEquals(LoginFailure.DIRECT_LOGIN_DISABLED, classify(oauthError = "unauthorized_client"))
        assertEquals(LoginFailure.DIRECT_LOGIN_DISABLED, classify(oauthError = "unsupported_grant_type"))
    }

    @Test
    fun networkProblemsAreNotCountedAsWrongCredentials() {
        assertEquals(
            LoginFailure.IDENTITY_PROVIDER_UNREACHABLE,
            classify(type = generalError, network = true),
        )
    }

    @Test
    fun invalidIdTokenIsReported() {
        assertEquals(LoginFailure.TOKEN_VALIDATION, classify(type = generalError, idToken = true))
    }

    @Test
    fun unknownErrorsFallBackToAGenericMessage() {
        assertEquals(LoginFailure.UNEXPECTED, classify(oauthError = "invalid_client"))
        assertEquals(LoginFailure.UNEXPECTED, classify(type = generalError))
    }

    @Test
    fun languageDefaultsToSpanishUnlessThePhoneIsInEnglish() {
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromSystem(Locale.US))
        assertEquals(AppLanguage.SPANISH, AppLanguage.fromSystem(Locale.forLanguageTag("es-CO")))
        assertEquals(AppLanguage.SPANISH, AppLanguage.fromSystem(Locale.FRANCE))
    }

    @Test
    fun savedLanguageTagsAreParsed() {
        assertEquals(AppLanguage.SPANISH, AppLanguage.fromTag("es"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("en"))
        assertNull(AppLanguage.fromTag("pt"))
        assertNull(AppLanguage.fromTag(null))
    }
}
