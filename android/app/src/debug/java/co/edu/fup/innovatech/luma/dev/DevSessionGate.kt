package co.edu.fup.innovatech.luma.dev

import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import co.edu.fup.innovatech.luma.ui.components.LumaHeaderBrush
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.Image
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import co.edu.fup.innovatech.luma.R
import co.edu.fup.innovatech.luma.domain.model.UserRole
import co.edu.fup.innovatech.luma.domain.model.UserSession
import co.edu.fup.innovatech.luma.ui.welcome.WelcomeScreen

@Composable
fun DevSessionGate(
    authenticatedSession: UserSession?,
    isAuthenticating: Boolean,
    authenticationError: String?,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    content: @Composable (UserSession?, Boolean) -> Unit,
) {
    var selectedRole by rememberSaveable { mutableStateOf<UserRole?>(null) }
    val realSession = authenticatedSession

    if (realSession != null) {
        // Igual que en release: sin barra de prueba; cada módulo tiene su propio "Cerrar sesión".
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
                content(realSession, true)
            }
        }
        return
    }

    val role = selectedRole
    if (role == null) {
        DevRolePicker(
            isAuthenticating = isAuthenticating,
            authenticationError = authenticationError,
            onSignIn = onSignIn,
            onSelect = { selectedRole = it },
        )
        return
    }

    val testSession = DevSessions.forRole(role)
    Column(Modifier.fillMaxSize()) {
        SessionBanner(
            title = "Perfil de prueba · ${testSession.displayName}",
            actionLabel = "Cambiar perfil",
            onAction = { selectedRole = null },
            secondaryAction = "Iniciar sesión real",
            onSecondaryAction = onSignIn,
            isAuthenticating = isAuthenticating,
        )
        if (authenticationError != null) {
            Text(
                text = authenticationError,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Box(
            Modifier
                .weight(1f)
                .consumeWindowInsets(WindowInsets.statusBars),
        ) {
            content(testSession, false)
        }
    }
}

@Composable
private fun SessionBanner(
    title: String,
    actionLabel: String,
    onAction: () -> Unit,
    secondaryAction: String? = null,
    onSecondaryAction: () -> Unit = {},
    isAuthenticating: Boolean = false,
) {
    Surface(
        color = Color.Transparent,
        contentColor = Color.White,
        modifier = Modifier.fillMaxWidth().background(LumaHeaderBrush),
    ) {
        Row(
            modifier = Modifier
                .statusBarsPadding()
                .padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f),
            )
            if (secondaryAction != null) {
                TextButton(
                    onClick = onSecondaryAction,
                    enabled = !isAuthenticating,
                ) {
                    Text(if (isAuthenticating) "Conectando…" else secondaryAction, color = Color.White)
                }
            }
            TextButton(onClick = onAction) { Text(actionLabel, color = Color.White) }
        }
    }
}

@Composable
private fun DevRolePicker(
    isAuthenticating: Boolean,
    authenticationError: String?,
    onSignIn: () -> Unit,
    onSelect: (UserRole) -> Unit,
) {
    // Misma pantalla que release; aquí las tarjetas de roles abren perfiles de prueba.
    WelcomeScreen(
        isAuthenticating = isAuthenticating,
        authenticationError = authenticationError,
        onSignIn = onSignIn,
        onRoleSelected = onSelect,
    )
}
