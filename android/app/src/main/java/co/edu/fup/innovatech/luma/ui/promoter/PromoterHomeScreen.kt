package co.edu.fup.innovatech.luma.ui.promoter

import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Image
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.edu.fup.innovatech.luma.R
import co.edu.fup.innovatech.luma.data.remote.AccessTokenProvider
import co.edu.fup.innovatech.luma.data.remote.LumaCasesRepository
import co.edu.fup.innovatech.luma.data.remote.PromoterCaseStatus
import co.edu.fup.innovatech.luma.data.remote.PromoterCaseSummary
import co.edu.fup.innovatech.luma.domain.model.UserSession
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException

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

private enum class PromoterTab(val label: String, val icon: ImageVector) {
    HOME("Inicio", Icons.Outlined.Home),
    CASES("Mis casos", Icons.AutoMirrored.Outlined.List),
    HELP("Ayuda", Icons.AutoMirrored.Outlined.HelpOutline),
    PROFILE("Perfil", Icons.Outlined.PersonOutline),
}

@Composable
fun PromoterHomeScreen(
    session: UserSession,
    state: PromoterHomeUiState,
    isOidcAuthenticated: Boolean,
    casesRepository: LumaCasesRepository?,
    accessTokenProvider: AccessTokenProvider?,
    onNewCase: () -> Unit,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
) {
    var selectedTab by remember { mutableStateOf(PromoterTab.HOME) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            PromoterTopBar(state = state)
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 0.dp,
                windowInsets = WindowInsets(0.dp),
            ) {
                PromoterTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        icon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                            )
                        },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.secondary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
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
            PromoterTab.CASES -> MyCasesTab(
                isOidcAuthenticated = isOidcAuthenticated,
                casesRepository = casesRepository,
                accessTokenProvider = accessTokenProvider,
                onSignIn = onSignIn,
                modifier = Modifier.padding(innerPadding),
            )
            PromoterTab.HELP -> InformationTab(
                title = "Ayuda",
                message = "La guía paso a paso se incorporará en una próxima iteración.",
                modifier = Modifier.padding(innerPadding),
            )
            PromoterTab.PROFILE -> ProfileTab(
                session = session,
                isOidcAuthenticated = isOidcAuthenticated,
                onSignOut = onSignOut,
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}

@Composable
private fun PromoterTopBar(state: PromoterHomeUiState) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Image(
                painter = painterResource(R.drawable.luma_logo_horizontal),
                contentDescription = "LUMA",
                modifier = Modifier.width(100.dp).height(40.dp),
                contentScale = ContentScale.Fit,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val connectionLabel = when (state.isConnected) {
                    true -> "Con conexión"
                    false -> "Sin conexión"
                    null -> "Sin verificar"
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (state.isConnected == true) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = when (state.isConnected) {
                                true -> Icons.Outlined.Wifi
                                false -> Icons.Outlined.WifiOff
                                null -> Icons.Outlined.Wifi
                            },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = connectionLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudUpload,
                        contentDescription = "Casos pendientes de envío",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = state.pendingUploads?.toString() ?: "—",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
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
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Hola, ${session.displayName}",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            state.healthFacility?.let { facility ->
                Text(
                    text = facility,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            Button(
                onClick = onNewCase,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text("+   Nuevo caso", fontSize = 18.sp, fontWeight = FontWeight.Bold)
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
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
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
                            color = MaterialTheme.colorScheme.primary,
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
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            "Hay una nueva versión del modelo disponible",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            "La instalación del modelo estará disponible en una próxima iteración.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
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
        modifier = modifier.height(104.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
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
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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

private sealed interface MyCasesUiState {
    data object Loading : MyCasesUiState
    data object Empty : MyCasesUiState
    data object SignInRequired : MyCasesUiState
    data object ApiNotConfigured : MyCasesUiState
    data class Loaded(val cases: List<PromoterCaseSummary>) : MyCasesUiState
    data class Error(val message: String, val requiresSignIn: Boolean = false) : MyCasesUiState
}

@Composable
private fun MyCasesTab(
    isOidcAuthenticated: Boolean,
    casesRepository: LumaCasesRepository?,
    accessTokenProvider: AccessTokenProvider?,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var retry by remember { mutableStateOf(0) }
    var casesState by remember { mutableStateOf<MyCasesUiState>(MyCasesUiState.Loading) }

    LaunchedEffect(retry, isOidcAuthenticated, casesRepository, accessTokenProvider) {
        if (!isOidcAuthenticated || accessTokenProvider == null) {
            casesState = MyCasesUiState.SignInRequired
            return@LaunchedEffect
        }
        val repository = casesRepository
        if (repository == null) {
            casesState = MyCasesUiState.ApiNotConfigured
            return@LaunchedEffect
        }

        casesState = MyCasesUiState.Loading
        try {
            val accessToken = accessTokenProvider.freshAccessToken()
            val cases = repository.myCases(accessToken)
            casesState = if (cases.isEmpty()) {
                MyCasesUiState.Empty
            } else {
                MyCasesUiState.Loaded(cases)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: HttpException) {
            casesState = when (error.code()) {
                401 -> MyCasesUiState.Error(
                    "La sesión expiró o fue rechazada. Inicia sesión de nuevo.",
                    requiresSignIn = true,
                )
                403 -> MyCasesUiState.Error("Esta cuenta no tiene permiso para consultar casos.")
                else -> MyCasesUiState.Error("El API respondió con un error (${error.code()}).")
            }
        } catch (error: IOException) {
            casesState = MyCasesUiState.Error(
                "No fue posible conectar con el API. Verifica tu conexión e inténtalo otra vez.",
            )
        }
    }

    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Mis casos", style = MaterialTheme.typography.headlineSmall)
        when (val currentState = casesState) {
            MyCasesUiState.Loading -> Text("Cargando casos…")
            MyCasesUiState.Empty -> Text("Aún no tienes casos enviados al servidor.")
            MyCasesUiState.SignInRequired -> {
                Text("Inicia sesión con una cuenta habilitada para consultar tus casos.")
                Button(onClick = onSignIn) { Text("Iniciar sesión") }
            }
            MyCasesUiState.ApiNotConfigured -> {
                Text("El API de LUMA no está configurado en esta versión.")
            }
            is MyCasesUiState.Error -> {
                Text(currentState.message, color = MaterialTheme.colorScheme.error)
                if (currentState.requiresSignIn) {
                    Button(onClick = onSignIn) { Text("Iniciar sesión") }
                } else {
                    TextButton(onClick = { retry++ }) { Text("Reintentar") }
                }
            }
            is MyCasesUiState.Loaded -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(currentState.cases) { case -> MyCaseCard(case) }
                }
            }
        }
    }
}

@Composable
private fun MyCaseCard(case: PromoterCaseSummary) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "Caso ${case.id.take(8)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(case.healthFacility, style = MaterialTheme.typography.bodyMedium)
            Text(
                "${bodyZoneLabel(case.bodyZone)} · ${predictedClassLabel(case.predictedClass)}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "${case.status.toDisplayLabel()} · ${localDateTimeLabel(case.capturedAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                if (case.imageAvailable) "Imagen disponible" else "Sin imagen",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ProfileTab(
    session: UserSession,
    isOidcAuthenticated: Boolean,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Perfil", style = MaterialTheme.typography.headlineSmall)
        Text(session.displayName, style = MaterialTheme.typography.bodyLarge)
        Text(session.role.displayName, style = MaterialTheme.typography.bodyMedium)
        if (isOidcAuthenticated) {
            Button(onClick = onSignOut) { Text("Cerrar sesión") }
        } else {
            Text("Perfil de prueba · no autenticado")
        }
    }
}

internal fun bodyZoneLabel(bodyZone: String): String = when (bodyZone) {
    "HEAD_NECK" -> "Cabeza y cuello"
    "TRUNK" -> "Tronco"
    "RIGHT_ARM" -> "Brazo derecho"
    "LEFT_ARM" -> "Brazo izquierdo"
    "RIGHT_LEG" -> "Pierna derecha"
    "LEFT_LEG" -> "Pierna izquierda"
    else -> bodyZone
}

internal fun predictedClassLabel(predictedClass: String?): String = when (predictedClass) {
    "MALIGNANT" -> "Posible maligno"
    "BENIGN" -> "Benigno"
    "NON_NEOPLASTIC" -> "No neoplásico"
    null -> "No concluyente"
    else -> predictedClass
}

/** Fecha ISO-8601 de la API mostrada en la zona horaria del teléfono. */
internal fun localDateTimeLabel(isoDateTime: String, zone: ZoneId = ZoneId.systemDefault()): String =
    try {
        OffsetDateTime.parse(isoDateTime).atZoneSameInstant(zone).format(DATE_TIME_FORMAT)
    } catch (error: DateTimeParseException) {
        isoDateTime.replace('T', ' ').take(16)
    }

private val DATE_TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")

/** Etiquetas acordadas en docs/requisitos/sprint0_contratos.md. */
private fun PromoterCaseStatus.toDisplayLabel(): String = when (this) {
    PromoterCaseStatus.SUBMITTED -> "En revisión"
    PromoterCaseStatus.REVIEWED -> "Validado por dermatólogo"
}
