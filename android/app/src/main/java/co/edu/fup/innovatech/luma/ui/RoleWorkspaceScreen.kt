package co.edu.fup.innovatech.luma.ui

import co.edu.fup.innovatech.luma.ui.i18n.labelRes
import co.edu.fup.innovatech.luma.R
import androidx.compose.ui.res.stringResource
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
    val description = stringResource(
        when (feature) {
            RoleFeature.VIEW_OWN_CASES -> R.string.workspace_own_cases
            RoleFeature.REVIEW_CASES -> R.string.workspace_review
            RoleFeature.VIEW_MODEL_VERSIONS -> R.string.workspace_versions
            RoleFeature.MANAGE_USERS -> R.string.workspace_users
            RoleFeature.VIEW_HEALTH_FACILITIES -> R.string.workspace_facilities
            RoleFeature.SYSTEM_SETTINGS -> R.string.workspace_settings
            RoleFeature.CAPTURE_CASE -> R.string.workspace_capture
            RoleFeature.VIEW_EQUITY -> R.string.workspace_equity
        },
    )

    Column(modifier = Modifier.fillMaxSize()) {
        LumaHeaderBackRow(
            title = stringResource(feature.labelRes()),
            onBack = onBack,
            backDescription = stringResource(R.string.workspace_back_home),
        )
        LumaCard(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(description, style = MaterialTheme.typography.bodyMedium, color = LumaPalette.Muted)
        }
        LumaPrimaryButton(
            text = stringResource(R.string.workspace_back_home),
            onClick = onBack,
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        )
    }
}
