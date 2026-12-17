package co.edu.fup.innovatech.luma.dev

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.edu.fup.innovatech.luma.domain.model.UserSession

/**
 * Igual que en release: sin sesión, LumaNavHost muestra el inicio de sesión con usuario y
 * contraseña. Lo único propio de desarrollo es mostrar arriba los errores de autenticación que
 * ocurran con la sesión abierta (por ejemplo, al guardar la sesión cifrada).
 */
@Composable
fun DevSessionGate(
    authenticatedSession: UserSession?,
    isAuthenticating: Boolean,
    authenticationError: String?,
    onPasswordSignIn: (username: String, password: String) -> Unit,
    onSignOut: () -> Unit,
    content: @Composable (session: UserSession?, isOidcAuthenticated: Boolean, requestSignIn: () -> Unit) -> Unit,
) {
    if (authenticatedSession == null) {
        content(null, false) {}
        return
    }
    Column(Modifier.fillMaxSize()) {
        if (authenticationError != null) {
            Text(
                text = authenticationError,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Box(Modifier.weight(1f)) {
            content(authenticatedSession, true) {}
        }
    }
}
