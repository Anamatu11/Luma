package co.edu.fup.innovatech.luma.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.edu.fup.innovatech.luma.domain.model.RoleFeature
import co.edu.fup.innovatech.luma.domain.model.UserSession

@Composable
fun RoleHomeScreen(
    session: UserSession,
    features: List<RoleFeature>,
    onOpenFeature: (RoleFeature) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("LUMA")
        Text("Hola, ${session.displayName}")
        Text("Rol: ${session.role.displayName}")
        features.forEach { feature ->
            Button(onClick = { onOpenFeature(feature) }) {
                Text(feature.title)
            }
        }
    }
}
