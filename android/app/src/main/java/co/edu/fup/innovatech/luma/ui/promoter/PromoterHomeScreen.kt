package co.edu.fup.innovatech.luma.ui.promoter

import androidx.annotation.StringRes
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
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
import co.edu.fup.innovatech.luma.ui.components.LumaCard
import co.edu.fup.innovatech.luma.ui.components.LumaHeaderChip
import co.edu.fup.innovatech.luma.ui.components.LumaHeaderTitle
import co.edu.fup.innovatech.luma.ui.components.LumaIconBubble
import co.edu.fup.innovatech.luma.ui.components.LumaPalette
import co.edu.fup.innovatech.luma.ui.components.LumaPrimaryButton
import co.edu.fup.innovatech.luma.ui.components.LumaTopBar
import co.edu.fup.innovatech.luma.ui.components.lumaCard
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

private enum class PromoterTab(@StringRes val label: Int, val icon: ImageVector) {
    HOME(R.string.promoter_tab_home, Icons.Outlined.Home),
    CASES(R.string.promoter_tab_cases, Icons.AutoMirrored.Outlined.List),
    HELP(R.string.promoter_tab_help, Icons.AutoMirrored.Outlined.HelpOutline),
    PROFILE(R.string.promoter_tab_profile, Icons.Outlined.PersonOutline),
}

private val OfflineDot = Color(0xFFFFB74D)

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
        containerColor = LumaPalette.ScreenBackground,
        // Los márgenes del sistema ya los aplica LumaNavHost; aquí sumarían un espacio extra.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            LumaBottomBar(
                items = PromoterTab.entries.map { BottomBarItem(stringResource(it.label), it.icon) },
                selectedIndex = selectedTab.ordinal,
                onSelect = { selectedTab = PromoterTab.entries[it] },
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            PromoterTopBar(state = state)
            val tabModifier = Modifier.weight(1f).fillMaxWidth()
            when (selectedTab) {
                PromoterTab.HOME -> HomeContent(
                    session = session,
                    state = state.copy(newClinicalReviews = unreadReviews),
                    onNewCase = onNewCase,
                    onOpenReviews = { selectedTab = PromoterTab.CASES },
                    modifier = tabModifier,
                )
                PromoterTab.CASES -> MyCasesTab(
                    isOidcAuthenticated = isOidcAuthenticated,
                    casesRepository = casesRepository,
                    accessTokenProvider = accessTokenProvider,
                    onSignIn = onSignIn,
                    modifier = tabModifier,
                )
                PromoterTab.HELP -> HelpOnboarding(
                    onNewCase = onNewCase,
                    modifier = tabModifier,
                )
                PromoterTab.PROFILE -> PromoterProfile(
                    session = session,
                    state = state,
                    isOidcAuthenticated = isOidcAuthenticated,
                    onSignOut = onSignOut,
                    modifier = tabModifier,
                )
            }
        }
    }
}

@Composable
private fun PromoterTopBar(state: PromoterHomeUiState) {
    LumaTopBar {
        LumaHeaderChip(
            text = when (state.isConnected) {
                true -> stringResource(R.string.common_connected)
                false -> stringResource(R.string.common_offline)
                null -> stringResource(R.string.common_checking)
            },
            dotColor = when (state.isConnected) {
                true -> LumaPalette.Online
                false -> OfflineDot
                null -> Color.White.copy(alpha = 0.6f)
            },
        )
        LumaHeaderChip(
            text = state.pendingUploads?.toString() ?: "—",
            icon = Icons.Outlined.CloudUpload,
            description = stringResource(
                R.string.promoter_pending_sync_description,
                state.pendingUploads?.toString() ?: stringResource(R.string.common_no_data),
            ),
        )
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
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            LumaHeaderTitle(
                eyebrow = stringResource(R.string.promoter_home_eyebrow),
                title = stringResource(R.string.promoter_home_greeting, session.displayName),
                subtitle = state.healthFacility,
                extendBelow = 44.dp,
                bottomPadding = 12.dp,
            )
        }
        item { NewCaseHero(onNewCase, Modifier.padding(horizontal = 16.dp)) }
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(horizontal = 16.dp),
            ) {
                SummaryCard(
                    value = state.casesToday?.toString() ?: "—",
                    label = stringResource(R.string.promoter_home_cases_today),
                    icon = Icons.Outlined.Schedule,
                    modifier = Modifier.weight(1f),
                )
                SummaryCard(
                    value = state.pendingUploads?.toString() ?: "—",
                    label = stringResource(R.string.promoter_home_pending_sync),
                    icon = Icons.Outlined.CloudUpload,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        item {
            val reviewCount = state.newClinicalReviews
            if (reviewCount != null && reviewCount > 0) {
                LumaCard(
                    onClick = onOpenReviews,
                    contentPadding = 16.dp,
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.size(44.dp).background(LumaPalette.SoftNavy, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = reviewCount.toString(),
                                color = LumaPalette.Navy,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pluralStringResource(R.plurals.promoter_home_new_reviews, reviewCount),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.promoter_home_see_in_cases),
                                style = MaterialTheme.typography.labelMedium,
                                color = LumaPalette.Muted,
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = null,
                            tint = LumaPalette.Navy,
                        )
                    }
                }
            }
        }
        item {
            if (state.modelUpdateAvailable == true) {
                LumaCard(
                    contentPadding = 16.dp,
                    spacing = 6.dp,
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) {
                    Text(
                        stringResource(R.string.promoter_home_model_update),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = LumaPalette.Navy,
                    )
                    Text(
                        stringResource(R.string.promoter_home_model_update_detail),
                        style = MaterialTheme.typography.labelMedium,
                        color = LumaPalette.Muted,
                    )
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

/** Tarjeta principal del Inicio: acceso al registro de un caso nuevo. */
@Composable
private fun NewCaseHero(onNewCase: () -> Unit, modifier: Modifier = Modifier) {
    LumaCard(modifier = modifier, contentPadding = 20.dp, spacing = 20.dp) {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(R.string.promoter_home_screening_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = LumaPalette.Navy,
                )
                Text(
                    stringResource(R.string.promoter_home_screening_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LumaPalette.Muted,
                )
            }
            LumaIconBubble(
                icon = Icons.Outlined.AddAPhoto,
                filled = true,
                size = 52.dp,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
        LumaPrimaryButton(
            text = stringResource(R.string.promoter_home_new_case),
            onClick = onNewCase,
            trailingIcon = Icons.AutoMirrored.Outlined.ArrowForward,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SummaryCard(
    value: String,
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .height(124.dp)
            .lumaCard()
            .semantics(mergeDescendants = true) {}
            .padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = LumaPalette.Navy,
                modifier = Modifier.weight(1f),
            )
            LumaIconBubble(icon)
        }
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = LumaPalette.Muted)
    }
}
