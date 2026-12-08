package co.edu.fup.innovatech.luma.dev

import androidx.compose.runtime.Composable
import co.edu.fup.innovatech.luma.domain.model.UserSession

@Composable
fun DevSessionGate(
    authenticatedSession: UserSession?,
    isAuthenticating: Boolean,
    authenticationError: String?,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    content: @Composable (UserSession?, Boolean) -> Unit,
) {
    content(authenticatedSession, authenticatedSession != null)
}
