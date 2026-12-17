package co.edu.fup.innovatech.luma.ui

import co.edu.fup.innovatech.luma.ui.i18n.labelRes
import co.edu.fup.innovatech.luma.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.edu.fup.innovatech.luma.domain.model.RoleFeature
import co.edu.fup.innovatech.luma.domain.model.UserSession
import co.edu.fup.innovatech.luma.ui.components.LumaCard
import co.edu.fup.innovatech.luma.ui.components.LumaHeaderChip
import co.edu.fup.innovatech.luma.ui.components.LumaHeaderTitle
import co.edu.fup.innovatech.luma.ui.components.LumaPalette
import co.edu.fup.innovatech.luma.ui.components.LumaSecondaryButton
import co.edu.fup.innovatech.luma.ui.components.LumaTopBar

@Composable
fun RoleHomeScreen(
    session: UserSession,
    features: List<RoleFeature>,
    isOidcAuthenticated: Boolean,
    onSignOut: () -> Unit,
    onOpenFeature: (RoleFeature) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        LumaTopBar {
            LumaHeaderChip(text = stringResource(session.role.labelRes()))
        }
        LumaHeaderTitle(
            title = stringResource(R.string.promoter_home_greeting, session.displayName),
            subtitle = if (isOidcAuthenticated) {
                stringResource(R.string.role_home_role, stringResource(session.role.labelRes()))
            } else {
                stringResource(R.string.role_home_test)
            },
        )
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            features.forEach { feature ->
                LumaCard(onClick = { onOpenFeature(feature) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(feature.labelRes()),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = LumaPalette.Navy,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = null,
                            tint = LumaPalette.Navy,
                        )
                    }
                }
            }
            if (isOidcAuthenticated) {
                LumaSecondaryButton(
                    text = stringResource(R.string.common_sign_out),
                    onClick = onSignOut,
                    contentColor = LumaPalette.Danger,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
