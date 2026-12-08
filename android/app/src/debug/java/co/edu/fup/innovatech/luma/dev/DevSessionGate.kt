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

/**
 * Versión DEBUG: permite elegir un rol de prueba para revisar las pantallas de cada rol
 * antes de integrar el inicio de sesión OIDC (Sprint 3).
 * La versión de src/release no tiene sesión y mantiene la app cerrada.
 */
@Composable
fun DevSessionGate(content: @Composable (UserSession?) -> Unit) {
    var selectedRole by rememberSaveable { mutableStateOf<UserRole?>(null) }
    val role = selectedRole

    if (role == null) {
        DevRolePicker(onSelect = { selectedRole = it })
        return
    }

    val session = DevSessions.forRole(role)
    Column(Modifier.fillMaxSize()) {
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
                    text = "Perfil de prueba · ${session.displayName}",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = { selectedRole = null }) { Text("Cambiar perfil") }
            }
        }
        Box(
            Modifier
                .weight(1f)
                .consumeWindowInsets(WindowInsets.statusBars),
        ) {
            content(session)
        }
    }
}

@Composable
private fun DevRolePicker(onSelect: (UserRole) -> Unit) {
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
        Text("Selecciona un perfil", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Perfiles temporales para probar la navegación. No son cuentas autenticadas " +
                "y no están disponibles en la versión de producción.",
            style = MaterialTheme.typography.bodyMedium,
        )
        UserRole.entries.forEach { role ->
            Button(onClick = { onSelect(role) }, modifier = Modifier.fillMaxWidth()) {
                Text(role.displayName)
            }
        }
    }
}
