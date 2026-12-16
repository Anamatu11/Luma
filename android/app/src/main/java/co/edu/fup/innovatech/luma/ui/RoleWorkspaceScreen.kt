package co.edu.fup.innovatech.luma.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import co.edu.fup.innovatech.luma.ui.components.LumaCard
import co.edu.fup.innovatech.luma.ui.components.LumaHeaderBackRow
import co.edu.fup.innovatech.luma.ui.components.LumaPalette
import co.edu.fup.innovatech.luma.ui.components.LumaPrimaryButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.edu.fup.innovatech.luma.domain.model.RoleFeature

@Composable
fun RoleWorkspaceScreen(feature: RoleFeature, onBack: () -> Unit) {
    val description = when (feature) {
        RoleFeature.VIEW_OWN_CASES ->
            "La consulta de casos estará disponible cuando se conecte el servicio de casos."
        RoleFeature.REVIEW_CASES ->
            "La bandeja de revisión estará disponible cuando se conecten los casos y las revisiones."
        RoleFeature.VIEW_MODEL_VERSIONS ->
            "Las versiones del modelo estarán disponibles cuando se conecte el servicio administrativo."
        RoleFeature.MANAGE_USERS ->
            "La gestión de usuarios requiere autenticación y administración de usuarios en la API."
        RoleFeature.VIEW_HEALTH_FACILITIES ->
            "Las métricas de Puestos de Salud estarán disponibles cuando se conecte el servicio administrativo."
        RoleFeature.SYSTEM_SETTINGS ->
            "La configuración centralizada estará disponible al conectar los servicios de administración."
        RoleFeature.CAPTURE_CASE ->
            "Usa la captura para registrar un caso."
        RoleFeature.VIEW_EQUITY ->
            "Consulta el panel de equidad."
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LumaHeaderBackRow(title = feature.title, onBack = onBack, backDescription = "Volver al inicio")
        LumaCard(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(description, style = MaterialTheme.typography.bodyMedium, color = LumaPalette.Muted)
        }
        LumaPrimaryButton(
            text = "Volver al inicio",
            onClick = onBack,
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        )
    }
}
