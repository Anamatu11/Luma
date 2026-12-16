package co.edu.fup.innovatech.luma.ui.promoter

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import co.edu.fup.innovatech.luma.ui.components.BottomBarItem
import co.edu.fup.innovatech.luma.ui.components.LumaBottomBar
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

private val HomeNavy = Color(0xFF0B3A66)
private val HeroEnd = Color(0xFF0E5F86)
private val HomeTeal = Color(0xFF0E6E86)
private val HomeBackground = Color(0xFFF7F9FC)
private val TileBackground = Color(0xFFEEF2F7)
private val ChipNeutral = Color(0xFFEAF0F6)
private val OnlineContainer = Color(0xFFE3F5EC)
private val OnlineContent = Color(0xFF1D6B45)
private val MutedHomeText = Color(0xFF5B6773)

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
        containerColor = HomeBackground,
        topBar = {
            PromoterTopBar(state = state)
        },
        bottomBar = {
            LumaBottomBar(
                items = PromoterTab.entries.map { BottomBarItem(it.label, it.icon) },
                selectedIndex = selectedTab.ordinal,
                onSelect = { selectedTab = PromoterTab.entries[it] },
            )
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
            PromoterTab.HELP -> HelpOnboarding(
                onNewCase = onNewCase,
                modifier = Modifier.padding(innerPadding),
            )
            PromoterTab.PROFILE -> PromoterProfile(
                session = session,
                state = state,
                isOidcAuthenticated = isOidcAuthenticated,
                onSignOut = onSignOut,
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}

@Composable
private fun PromoterTopBar(state: PromoterHomeUiState) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(HomeBackground)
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
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val online = state.isConnected == true
            StatusChip(
                icon = if (state.isConnected == false) Icons.Outlined.WifiOff else Icons.Outlined.Wifi,
                text = when (state.isConnected) {
                    true -> "Con conexión"
                    false -> "Sin conexión"
                    null -> "Verificando"
                },
                container = if (online) OnlineContainer else ChipNeutral,
                content = if (online) OnlineContent else MutedHomeText,
            )
            StatusChip(
                icon = Icons.Outlined.CloudUpload,
                text = state.pendingUploads?.toString() ?: "—",
                container = ChipNeutral,
                content = HomeNavy,
                description = "Casos por sincronizar: ${state.pendingUploads ?: "sin dato"}",
            )
        }
    }
}

@Composable
private fun StatusChip(
    icon: ImageVector,
    text: String,
    container: Color,
    content: Color,
    description: String? = null,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = container,
        contentColor = content,
        modifier = if (description != null) Modifier.semantics { contentDescription = description } else Modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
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
            .background(HomeBackground)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "ATENCIÓN PRIMARIA",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                color = HomeTeal,
            )
            Text(
                text = "Hola, ${session.displayName}",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            state.healthFacility?.let { facility ->
                Text(
                    text = facility,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedHomeText,
                )
            }
        }
        item { NewCaseHero(onNewCase) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SummaryCard(
                    value = state.casesToday?.toString() ?: "—",
                    label = "Casos de hoy",
                    icon = Icons.Outlined.Schedule,
                    modifier = Modifier.weight(1f),
                )
                SummaryCard(
                    value = state.pendingUploads?.toString() ?: "—",
                    label = "Por sincronizar",
                    icon = Icons.Outlined.CloudUpload,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        item {
            val reviewCount = state.newClinicalReviews
            if (reviewCount != null && reviewCount > 0) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = TileBackground,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = reviewCount.toString(),
                            color = HomeNavy,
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
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = TileBackground,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            "Hay una nueva versión del modelo disponible",
                            style = MaterialTheme.typography.bodyMedium,
                            color = HomeNavy,
                        )
                        Text(
                            "La instalación del modelo estará disponible en una próxima iteración.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MutedHomeText,
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

/** Tarjeta principal del Inicio: acceso al registro de un caso nuevo. */
@Composable
private fun NewCaseHero(onNewCase: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(HomeNavy, HeroEnd)))
            .padding(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Tamizaje cutáneo",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Text(
                        "Consentimiento, registro y análisis sin conexión",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }
                Box(
                    modifier = Modifier
                        .padding(start = 12.dp)
                        .size(52.dp)
                        .background(Color.White.copy(alpha = 0.15f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.AddAPhoto,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            Surface(
                onClick = onNewCase,
                shape = RoundedCornerShape(50),
                color = Color.White,
                contentColor = HomeNavy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Nuevo caso",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null)
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(
    value: String,
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = TileBackground,
        modifier = modifier
            .height(132.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineMedium,
                    color = HomeNavy,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier.size(36.dp).background(Color.White, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = HomeNavy, modifier = Modifier.size(20.dp))
                }
            }
            Text(text = label, style = MaterialTheme.typography.bodyLarge, color = MutedHomeText)
        }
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
