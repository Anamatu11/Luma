package co.edu.fup.innovatech.luma.dev

import androidx.compose.runtime.Composable
import co.edu.fup.innovatech.luma.domain.model.UserSession

/**
 * Versión RELEASE: no existe sesión de desarrollo. Sin una sesión validada por el
 * proveedor de identidad (Sprint 3), la app permanece cerrada.
 */
@Composable
fun DevSessionGate(content: @Composable (UserSession?) -> Unit) {
    content(null)
}
