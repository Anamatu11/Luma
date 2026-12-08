package co.edu.fup.innovatech.luma.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.Image
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import co.edu.fup.innovatech.luma.R
import co.edu.fup.innovatech.luma.domain.model.RoleFeature
import co.edu.fup.innovatech.luma.domain.model.UserSession

@Composable
fun RoleHomeScreen(
    session: UserSession,
    features: List<RoleFeature>,
    isOidcAuthenticated: Boolean,
    onSignOut: () -> Unit,
    onOpenFeature: (RoleFeature) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Image(
            painter = painterResource(R.drawable.luma_logo_horizontal),
            contentDescription = "LUMA",
            modifier = Modifier.width(150.dp).height(54.dp),
            contentScale = ContentScale.Fit,
        )
        Text("Hola, ${session.displayName}")
        Text("Rol: ${session.role.displayName}")
        if (isOidcAuthenticated) {
            TextButton(onClick = onSignOut) { Text("Cerrar sesión") }
        } else {
            Text("Perfil de prueba · no autenticado")
        }
        features.forEach { feature ->
            Button(onClick = { onOpenFeature(feature) }) {
                Text(feature.title)
            }
        }
    }
}
