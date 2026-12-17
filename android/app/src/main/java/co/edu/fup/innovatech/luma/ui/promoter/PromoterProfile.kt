package co.edu.fup.innovatech.luma.ui.promoter

import co.edu.fup.innovatech.luma.ui.i18n.rememberCardTexts
import co.edu.fup.innovatech.luma.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import co.edu.fup.innovatech.luma.BuildConfig
import co.edu.fup.innovatech.luma.domain.model.UserSession
import co.edu.fup.innovatech.luma.ui.admin.InstalledModel
import co.edu.fup.innovatech.luma.ui.admin.parseInstalledModel
import co.edu.fup.innovatech.luma.ui.components.FitToScreen
import co.edu.fup.innovatech.luma.ui.components.LumaPalette
import co.edu.fup.innovatech.luma.ui.components.LumaSecondaryButton
import co.edu.fup.innovatech.luma.ui.components.ProfileAccountHeader
import co.edu.fup.innovatech.luma.ui.components.ProfileInfoRow
import co.edu.fup.innovatech.luma.ui.components.ProfileNoteRow
import co.edu.fup.innovatech.luma.ui.components.ProfileRowDivider
import co.edu.fup.innovatech.luma.ui.components.ProfileSectionCard
import co.edu.fup.innovatech.luma.ui.components.lumaHeaderBackdrop
import androidx.compose.foundation.layout.Spacer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
    val classifierName = stringResource(R.string.profile_model_classifier)
    val cardTexts = rememberCardTexts()
    var model by remember { mutableStateOf<InstalledModel?>(null) }
    LaunchedEffect(Unit) {
        model = runCatching {
            withContext(Dispatchers.IO) {
                context.assets.open("model_card.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            }.let { parseInstalledModel(classifierName, it) }
        }.getOrNull()
    }

    FitToScreen(modifier = modifier.fillMaxSize()) {
        Column {
        // El encabezado azul continúa detrás de la tarjeta de la cuenta.
        Spacer(Modifier.fillMaxWidth().height(4.dp).lumaHeaderBackdrop(extendBelow = 56.dp))
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ProfileAccountHeader(session, isOidcAuthenticated)

            ProfileSectionCard(stringResource(R.string.profile_activity)) {
                ProfileInfoRow(
                    icon = if (state.isConnected == false) Icons.Outlined.WifiOff else Icons.Outlined.Wifi,
                    label = stringResource(R.string.profile_connection),
                    value = when (state.isConnected) {
                        true -> stringResource(R.string.common_connected)
                        false -> stringResource(R.string.common_offline)
                        null -> "—"
                    },
                )
                ProfileRowDivider()
                ProfileInfoRow(Icons.Outlined.Today, stringResource(R.string.promoter_home_cases_today), state.casesToday?.toString() ?: "—")
                ProfileRowDivider()
                ProfileInfoRow(
                    icon = if ((state.pendingUploads ?: 0) > 0) Icons.Outlined.CloudOff else Icons.Outlined.CloudUpload,
                    label = stringResource(R.string.profile_pending_uploads),
                    value = state.pendingUploads?.toString() ?: "—",
                )
            }

            ProfileSectionCard(stringResource(R.string.profile_app)) {
                ProfileInfoRow(
                    icon = Icons.Outlined.Psychology,
                    label = stringResource(R.string.profile_model_in_use),
                    value = model?.name?.let(cardTexts::translate) ?: "—",
                    detail = model?.let {
                        stringResource(if (it.approved) R.string.profile_model_approved else R.string.profile_model_not_approved)
                    },
                )
                ProfileRowDivider()
                ProfileInfoRow(Icons.Outlined.Info, stringResource(R.string.profile_app_version), BuildConfig.VERSION_NAME)
            }

            ProfileSectionCard(stringResource(R.string.profile_security)) {
                ProfileNoteRow(Icons.Outlined.Timer, stringResource(R.string.profile_security_timeout))
                ProfileNoteRow(Icons.Outlined.Lock, stringResource(R.string.profile_security_encrypted))
                ProfileNoteRow(Icons.Outlined.PersonOff, stringResource(R.string.profile_security_no_name))
            }

            if (isOidcAuthenticated) {
                LumaSecondaryButton(
                    text = stringResource(R.string.common_sign_out),
                    onClick = onSignOut,
                    leadingIcon = Icons.AutoMirrored.Outlined.Logout,
                    contentColor = SignOutRed,
                    height = 50.dp,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        }
    }
}

/** Iniciales para el avatar: primera letra de las dos primeras palabras del nombre. */
internal fun initials(name: String): String =
    name.trim()
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { "?" }
