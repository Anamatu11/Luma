package co.edu.fup.innovatech.luma.dev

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
import androidx.compose.ui.unit.dp
import co.edu.fup.innovatech.luma.R
import co.edu.fup.innovatech.luma.domain.model.UserRole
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
    var selectedRole by rememberSaveable { mutableStateOf<UserRole?>(null) }
    val realSession = authenticatedSession

    if (realSession != null) {
        Column(Modifier.fillMaxSize()) {
            SessionBanner(
                title = "Sesión verificada · ${realSession.displayName}",
                actionLabel = "Cerrar sesión",
                onAction = {
                    selectedRole = null
                    onSignOut()
                },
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
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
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
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (secondaryAction != null) {
                TextButton(
                    onClick = onSecondaryAction,
                    enabled = !isAuthenticating,
                ) {
                    Text(if (isAuthenticating) "Conectando…" else secondaryAction)
                }
            }
            TextButton(onClick = onAction) { Text(actionLabel) }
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
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Image(
            painter = painterResource(R.drawable.luma_logo_vertical),
            contentDescription = "Logo de LUMA",
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp),
            contentScale = ContentScale.Fit,
        )
        Text(
            "Inicia sesión o selecciona un perfil de prueba",
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            "Los perfiles temporales solo prueban navegación; no autentican llamadas al API.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(
            onClick = onSignIn,
            enabled = !isAuthenticating,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (isAuthenticating) "Conectando…" else "Iniciar sesión con LUMA")
        }
        if (authenticationError != null) {
            Text(authenticationError, color = MaterialTheme.colorScheme.error)
        }
        UserRole.entries.forEach { role ->
            Button(onClick = { onSelect(role) }, modifier = Modifier.fillMaxWidth()) {
                Text("Probar ${role.displayName}")
            }
        }
    }
}
