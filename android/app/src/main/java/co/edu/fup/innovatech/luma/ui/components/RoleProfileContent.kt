package co.edu.fup.innovatech.luma.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import co.edu.fup.innovatech.luma.domain.model.UserSession
import co.edu.fup.innovatech.luma.ui.promoter.initials

private val VerifiedGreen = Color(0xFF0AAC23)

/**
 * Perfil de los roles Especialista y Administrador, con el mismo diseño del perfil del Promotor:
 * tarjeta de la cuenta sobre el encabezado azul y el botón de sesión.
 */
@Composable
fun RoleProfileContent(
    session: UserSession,
    isOidcAuthenticated: Boolean,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    showHeaderBackdrop: Boolean = true,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        if (showHeaderBackdrop) {
            Spacer(Modifier.fillMaxWidth().height(4.dp).lumaHeaderBackdrop(extendBelow = 56.dp))
        } else {
            Spacer(Modifier.height(4.dp))
        }
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(modifier = Modifier.fillMaxWidth().lumaCard()) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(
                        modifier = Modifier.size(60.dp).background(LumaHeaderBrush, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            initials(session.displayName),
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            session.displayName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = LumaPalette.Navy,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Surface(
                            color = LumaPalette.SoftNavy,
                            contentColor = LumaPalette.Navy,
                            shape = RoundedCornerShape(50),
                        ) {
                            Text(
                                session.role.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                if (isOidcAuthenticated) Icons.Outlined.VerifiedUser else Icons.Outlined.Info,
                                contentDescription = null,
                                tint = if (isOidcAuthenticated) VerifiedGreen else LumaPalette.Muted,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                if (isOidcAuthenticated) "Sesión verificada con LUMA" else "Perfil de prueba",
                                style = MaterialTheme.typography.bodySmall,
                                color = LumaPalette.Muted,
                            )
                        }
                    }
                }
            }

            LumaSectionLabel("Sesión")
            LumaCard(spacing = 4.dp) {
                Text(
                    if (isOidcAuthenticated) {
                        "Sesión verificada con proveedor OIDC · Rol: ${session.role.displayName}"
                    } else {
                        "Perfil local de desarrollo (sin credenciales de red). " +
                            "Inicia sesión para operar sobre datos reales."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = LumaPalette.Muted,
                )
            }

            if (isOidcAuthenticated) {
                LumaSecondaryButton(
                    text = "Cerrar sesión",
                    onClick = onSignOut,
                    leadingIcon = Icons.AutoMirrored.Outlined.Logout,
                    contentColor = LumaPalette.Danger,
                    height = 50.dp,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                LumaPrimaryButton(
                    text = "Iniciar sesión",
                    onClick = onSignIn,
                    leadingIcon = Icons.AutoMirrored.Outlined.Login,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
