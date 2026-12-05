package co.edu.fup.innovatech.luma.ui.promoter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.edu.fup.innovatech.luma.domain.model.UserSession

/**
 * Estado de F1.1. Todo es null mientras no exista la fuente real (Room, conectividad, API):
 * la pantalla muestra "—" o no muestra el aviso, nunca valores inventados.
 */
data class PromoterHomeUiState(
    val isConnected: Boolean? = null,
    val casesToday: Int? = null,
    val pendingUploads: Int? = null,
    val newClinicalReviews: Int? = null,
    val modelUpdateAvailable: Boolean? = null,
    val healthFacility: String? = null,
)

private enum class PromoterTab(val label: String, val symbol: String) {
    HOME("Inicio", "⌂"),
    CASES("Mis casos", "≡"),
    HELP("Ayuda", "?"),
    PROFILE("Perfil", "○"),
}

@Composable
fun PromoterHomeScreen(
    session: UserSession,
    state: PromoterHomeUiState,
    onNewCase: () -> Unit,
) {
    var selectedTab by remember { mutableStateOf(PromoterTab.HOME) }

    Scaffold(
        containerColor = Color(0xFFF5F6F8),
        topBar = {
            PromoterTopBar(state = state)
        },
        bottomBar = {
            NavigationBar {
                PromoterTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        icon = { Text(tab.symbol, fontSize = 20.sp) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { innerPadding ->
        when (selectedTab) {
            PromoterTab.HOME -> HomeContent(
                session = session,
                state = state,
                onNewCase = onNewCase,
                modifier = Modifier.padding(innerPadding),
            )
            PromoterTab.CASES -> InformationTab(
                title = "Mis casos",
                message = "La lista de casos estará disponible cuando se implemente el almacenamiento local.",
                modifier = Modifier.padding(innerPadding),
            )
            PromoterTab.HELP -> InformationTab(
                title = "Ayuda",
                message = "La guía paso a paso se incorporará en una próxima iteración.",
                modifier = Modifier.padding(innerPadding),
            )
            PromoterTab.PROFILE -> InformationTab(
                title = "Perfil",
                message = "${session.displayName}\n${session.role.displayName}",
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}

@Composable
private fun PromoterTopBar(state: PromoterHomeUiState) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "LUMA",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF172A3A),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val connectionLabel = when (state.isConnected) {
                    true -> "Con conexión"
                    false -> "Sin conexión"
                    null -> "Conexión no verificada"
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (state.isConnected == true) {
                        Color(0xFFE6F4EA)
                    } else {
                        Color(0xFFE8E9EC)
                    },
                ) {
                    Text(
                        text = connectionLabel,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF263746),
                    )
                }
                Text(
                    text = "En cola: ${state.pendingUploads?.toString() ?: "—"}",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFF263746),
                )
            }
        }
    }
}

@Composable
private fun HomeContent(
    session: UserSession,
    state: PromoterHomeUiState,
    onNewCase: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Hola, ${session.displayName}",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF172A3A),
            )
            state.healthFacility?.let { facility ->
                Text(
                    text = facility,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF586674),
                )
            }
        }
        item {
            Button(
                onClick = onNewCase,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp),
                shape = RoundedCornerShape(8.dp),
            ) {
                Text("+   Nuevo caso", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SummaryCard(
                    value = state.casesToday?.toString() ?: "—",
                    label = "Casos de hoy",
                    modifier = Modifier.weight(1f),
                )
                SummaryCard(
                    value = state.pendingUploads?.toString() ?: "—",
                    label = "Pendientes de envío",
                    modifier = Modifier.weight(1f),
                )
            }
        }
        item {
            val reviewCount = state.newClinicalReviews
            if (reviewCount != null && reviewCount > 0) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = reviewCount.toString(),
                            color = Color(0xFF557FA3),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (reviewCount == 1) {
                                "Caso con revisión clínica nueva"
                            } else {
                                "Casos con revisión clínica nueva"
                            },
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
        item {
            if (state.modelUpdateAvailable == true) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFEAF2FB)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            "Hay una nueva versión del modelo disponible",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF234C70),
                        )
                        Text(
                            "La instalación del modelo estará disponible en una próxima iteración.",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF234C70),
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun SummaryCard(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.height(112.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF172A3A),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF344454),
            )
        }
    }
}

@Composable
private fun InformationTab(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Text(message, style = MaterialTheme.typography.bodyLarge)
    }
}
