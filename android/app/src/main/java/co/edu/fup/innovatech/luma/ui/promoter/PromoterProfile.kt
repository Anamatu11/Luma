package co.edu.fup.innovatech.luma.ui.promoter

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import co.edu.fup.innovatech.luma.BuildConfig
import co.edu.fup.innovatech.luma.domain.model.UserSession
import co.edu.fup.innovatech.luma.ui.admin.InstalledModel
import co.edu.fup.innovatech.luma.ui.admin.parseInstalledModel
import co.edu.fup.innovatech.luma.ui.components.FitToScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val Navy = Color(0xFF0B3A66)
private val CardOutline = Color(0xFFE1E4E8)
private val MutedText = Color(0xFF5B6773)
private val StatusGood = Color(0xFF0AAC23)
private val SignOutRed = Color(0xFFB3261E)

/** Perfil del Promotor: cuenta, actividad en el teléfono, modelo en uso y privacidad. */
@Composable
fun PromoterProfile(
    session: UserSession,
    state: PromoterHomeUiState,
    isOidcAuthenticated: Boolean,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var model by remember { mutableStateOf<InstalledModel?>(null) }
    LaunchedEffect(Unit) {
        model = runCatching {
            withContext(Dispatchers.IO) {
                context.assets.open("model_card.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            }.let { parseInstalledModel("Clasificador", it) }
        }.getOrNull()
    }

    FitToScreen(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AccountHeader(session, isOidcAuthenticated)

            SectionCard("Actividad en este teléfono") {
                InfoRow(
                    icon = if (state.isConnected == false) Icons.Outlined.WifiOff else Icons.Outlined.Wifi,
                    label = "Conexión",
                    value = when (state.isConnected) {
                        true -> "Con conexión"
                        false -> "Sin conexión"
                        null -> "—"
                    },
                )
                RowDivider()
                InfoRow(Icons.Outlined.Today, "Casos de hoy", state.casesToday?.toString() ?: "—")
                RowDivider()
                InfoRow(
                    icon = if ((state.pendingUploads ?: 0) > 0) Icons.Outlined.CloudOff else Icons.Outlined.CloudUpload,
                    label = "Pendientes de envío",
                    value = state.pendingUploads?.toString() ?: "—",
                )
            }

            SectionCard("Aplicación") {
                InfoRow(
                    icon = Icons.Outlined.Psychology,
                    label = "Modelo en uso",
                    value = model?.name ?: "—",
                    detail = model?.let { if (it.approved) "Aprobado por la Compuerta de equidad" else "No aprobado" },
                )
                RowDivider()
                InfoRow(Icons.Outlined.Info, "Versión de LUMA", BuildConfig.VERSION_NAME)
            }

            SectionCard("Seguridad y privacidad") {
                NoteRow(Icons.Outlined.Timer, "La sesión se cierra tras 5 minutos sin uso.")
                NoteRow(Icons.Outlined.Lock, "Fotos y datos de los casos se guardan cifrados en el teléfono.")
                NoteRow(Icons.Outlined.PersonOff, "El nombre del paciente nunca se envía al servidor.")
            }

            if (isOidcAuthenticated) {
                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, SignOutRed.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, tint = SignOutRed)
                    Text(
                        "Cerrar sesión",
                        color = SignOutRed,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(start = 10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountHeader(session: UserSession, isOidcAuthenticated: Boolean) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardOutline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier.size(64.dp).background(Navy, CircleShape),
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
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = Navy,
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        session.role.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        if (isOidcAuthenticated) Icons.Outlined.VerifiedUser else Icons.Outlined.Info,
                        contentDescription = null,
                        tint = if (isOidcAuthenticated) StatusGood else MutedText,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        if (isOidcAuthenticated) "Sesión verificada con LUMA" else "Perfil de prueba: no consulta la API",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedText,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            color = MutedText,
            fontWeight = FontWeight.SemiBold,
        )
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color.White,
            border = BorderStroke(1.dp, CardOutline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) { content() }
        }
    }
}

@Composable
private fun InfoRow(icon: ImageVector, label: String, value: String, detail: String? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
            .semantics { contentDescription = "$label: $value" + (detail?.let { ". $it" } ?: "") },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Navy, modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MutedText)
            if (detail != null) {
                Text(detail, style = MaterialTheme.typography.labelSmall, color = StatusGood)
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

@Composable
private fun NoteRow(icon: ImageVector, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Navy, modifier = Modifier.size(22.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun RowDivider() = HorizontalDivider(color = CardOutline)

/** Iniciales para el avatar: primera letra de las dos primeras palabras del nombre. */
internal fun initials(name: String): String =
    name.trim()
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { "?" }
