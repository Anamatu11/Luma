package co.edu.fup.innovatech.luma.ui.components

import co.edu.fup.innovatech.luma.ui.i18n.labelRes
import co.edu.fup.innovatech.luma.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import co.edu.fup.innovatech.luma.domain.model.UserSession
import co.edu.fup.innovatech.luma.ui.promoter.initials

/*
 * Piezas comunes de los perfiles por rol (Promotor y Revisor clínico): tarjeta de la cuenta,
 * secciones con título y filas de dato o de nota.
 */

private val ProfileStatusGood = Color(0xFF0AAC23)

/** Tarjeta de la cuenta: avatar con iniciales, nombre, rol y estado de la sesión. */
@Composable
fun ProfileAccountHeader(session: UserSession, isOidcAuthenticated: Boolean) {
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
                        stringResource(session.role.labelRes()),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        if (isOidcAuthenticated) Icons.Outlined.VerifiedUser else Icons.Outlined.Info,
                        contentDescription = null,
                        tint = if (isOidcAuthenticated) ProfileStatusGood else LumaPalette.Muted,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        stringResource(if (isOidcAuthenticated) R.string.profile_session_verified else R.string.profile_test_session),
                        style = MaterialTheme.typography.bodySmall,
                        color = LumaPalette.Muted,
                    )
                }
            }
        }
    }
}

/** Sección del perfil: etiqueta en mayúsculas y una tarjeta con sus filas. */
@Composable
fun ProfileSectionCard(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LumaSectionLabel(title)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .lumaCard(elevation = 6.dp)
                .padding(horizontal = 16.dp, vertical = 6.dp),
        ) { content() }
    }
}

/** Fila de dato: icono, etiqueta (con detalle opcional en verde) y valor a la derecha. */
@Composable
fun ProfileInfoRow(icon: ImageVector, label: String, value: String, detail: String? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
            .semantics { contentDescription = "$label: $value" + (detail?.let { ". $it" } ?: "") },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = LumaPalette.Navy, modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = LumaPalette.Muted)
            if (detail != null) {
                Text(detail, style = MaterialTheme.typography.labelSmall, color = ProfileStatusGood)
            }
        }
        Text(
            value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

/** Fila de nota: icono y un texto informativo. */
@Composable
fun ProfileNoteRow(icon: ImageVector, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = LumaPalette.Navy, modifier = Modifier.size(22.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun ProfileRowDivider() = HorizontalDivider(color = LumaPalette.Divider)
