package co.edu.fup.innovatech.luma.ui.admin

import co.edu.fup.innovatech.luma.data.remote.AccessTokenProvider
import co.edu.fup.innovatech.luma.data.remote.admin.AdminUsersRepository
import co.edu.fup.innovatech.luma.data.remote.admin.FacilitySummaryRepository
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import co.edu.fup.innovatech.luma.domain.model.RoleFeature
import co.edu.fup.innovatech.luma.domain.model.UserSession
import co.edu.fup.innovatech.luma.domain.model.canAccess
import co.edu.fup.innovatech.luma.ui.panel.PanelScreen

private enum class AdminTab(
    val title: String,
    val label: String,
    val feature: RoleFeature,
) {
    EQUITY("Equidad", "Equidad", RoleFeature.VIEW_EQUITY),
    VERSIONS("Versiones", "Versiones", RoleFeature.VIEW_MODEL_VERSIONS),
    USERS("Usuarios", "Usuarios", RoleFeature.MANAGE_USERS),
    HEALTH_FACILITIES("Puestos de Salud", "Puestos", RoleFeature.VIEW_HEALTH_FACILITIES),
}

@Composable
fun AdminHomeScreen(
    session: UserSession,
    isOidcAuthenticated: Boolean,
    onSignOut: () -> Unit,
    accessTokenProvider: AccessTokenProvider? = null,
) {
    val facilitySummaryRepository = remember(accessTokenProvider, isOidcAuthenticated) {
        accessTokenProvider?.let { provider ->
            FacilitySummaryRepository.create(provider, isAuthenticated = { isOidcAuthenticated })
        }
    }
    val usersRepository = remember(accessTokenProvider, isOidcAuthenticated) {
        accessTokenProvider?.let { provider ->
            AdminUsersRepository.create(provider, isAuthenticated = { isOidcAuthenticated })
        }
    }
    val tabs = remember(session.role) {
        AdminTab.entries.filter { session.role.canAccess(it.feature) }
    }
    var selectedTab by remember { mutableStateOf(AdminTab.EQUITY) }

    Scaffold(
        containerColor = Color.White,
        topBar = {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Administración", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${session.displayName} · ${session.role.displayName}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (isOidcAuthenticated) {
                        TextButton(onClick = onSignOut) { Text("Cerrar sesión") }
                    } else {
                        Text("Perfil de prueba", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = Color.White,
                tonalElevation = 0.dp,
                windowInsets = WindowInsets(0.dp),
            ) {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        icon = {
                            Icon(
                                imageVector = tab.icon(),
                                contentDescription = tab.title,
                            )
                        },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { innerPadding ->
        when (selectedTab) {
            AdminTab.EQUITY -> PanelScreen(
                onBack = null,
                modifier = Modifier.padding(innerPadding),
            )
            AdminTab.VERSIONS -> AdminSectionPlaceholder(
                title = "Versiones del modelo",
                message = "Las versiones aparecerán cuando la API publique un modelo aprobado.",
                modifier = Modifier.padding(innerPadding),
            )
            AdminTab.USERS -> UsersScreen(
                repository = usersRepository,
                currentUserId = session.userId,
                modifier = Modifier.padding(innerPadding),
            )
            AdminTab.HEALTH_FACILITIES -> HealthFacilitiesScreen(
                repository = facilitySummaryRepository,
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}

@Composable
private fun AdminSectionPlaceholder(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Text(message, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun AdminTab.icon() = when (this) {
    AdminTab.EQUITY -> Icons.AutoMirrored.Outlined.List
    AdminTab.VERSIONS -> Icons.Outlined.CloudUpload
    AdminTab.USERS -> Icons.Outlined.PersonOutline
    AdminTab.HEALTH_FACILITIES -> Icons.Outlined.LocationOn
}
