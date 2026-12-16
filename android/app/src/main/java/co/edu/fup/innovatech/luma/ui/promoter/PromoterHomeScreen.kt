package co.edu.fup.innovatech.luma.ui.promoter

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import co.edu.fup.innovatech.luma.notifications.REVIEW_CHECK_INTERVAL_MILLIS
import co.edu.fup.innovatech.luma.notifications.ReviewNotificationStore
import co.edu.fup.innovatech.luma.notifications.ReviewNotifier
import co.edu.fup.innovatech.luma.notifications.checkForNewReviews
import kotlinx.coroutines.delay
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
    val context = LocalContext.current
    val reviewStore = remember(context) { ReviewNotificationStore(context) }
    val unreadReviews by remember(session.userId) { reviewStore.observeUnreadCount(session.userId) }
        .collectAsState(initial = 0)

    // Permiso para avisar revisiones (Android 13+); se pide una vez por sesión de pantalla.
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }
    var askedNotificationPermission by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(isOidcAuthenticated) {
        if (
            isOidcAuthenticated &&
            !askedNotificationPermission &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !ReviewNotifier(context).canNotify()
        ) {
            askedNotificationPermission = true
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Mientras la app está abierta y con sesión, consulta revisiones nuevas cada minuto.
    LaunchedEffect(session.userId, isOidcAuthenticated, casesRepository, accessTokenProvider) {
        if (!isOidcAuthenticated || casesRepository == null || accessTokenProvider == null) {
            return@LaunchedEffect
        }
        while (true) {
            checkForNewReviews(context, session.userId, casesRepository, accessTokenProvider, reviewStore)
            delay(REVIEW_CHECK_INTERVAL_MILLIS)
        }
    }

    // Al abrir Mis casos, las revisiones nuevas quedan vistas.
    LaunchedEffect(selectedTab, unreadReviews) {
        if (selectedTab == PromoterTab.CASES && unreadReviews > 0) {
            reviewStore.markAllRead(session.userId)
        }
    }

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
                state = state.copy(newClinicalReviews = unreadReviews),
                onNewCase = onNewCase,
                onOpenReviews = { selectedTab = PromoterTab.CASES },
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
    onOpenReviews: () -> Unit,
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
                    onClick = onOpenReviews,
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (reviewCount == 1) {
                                    "Caso con revisión clínica nueva"
                                } else {
                                    "Casos con revisión clínica nueva"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Ver en Mis casos",
                                style = MaterialTheme.typography.labelMedium,
                                color = MutedHomeText,
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = null,
                            tint = HomeNavy,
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

