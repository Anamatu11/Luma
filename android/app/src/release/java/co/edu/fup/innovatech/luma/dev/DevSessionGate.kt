package co.edu.fup.innovatech.luma.dev

import androidx.compose.runtime.Composable
import co.edu.fup.innovatech.luma.domain.model.UserSession

@Composable
fun DevSessionGate(
    authenticatedSession: UserSession?,
    isAuthenticating: Boolean,
    authenticationError: String?,
    onPasswordSignIn: (username: String, password: String) -> Unit,
    onSignOut: () -> Unit,
    content: @Composable (session: UserSession?, isOidcAuthenticated: Boolean, requestSignIn: () -> Unit) -> Unit,
) {
    // En release no hay perfiles de prueba: sin sesión, LumaNavHost muestra el inicio de sesión.
    content(authenticatedSession, authenticatedSession != null) {}
}
