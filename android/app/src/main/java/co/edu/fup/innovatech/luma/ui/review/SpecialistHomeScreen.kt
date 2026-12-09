package co.edu.fup.innovatech.luma.ui.review

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.PersonOutline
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.edu.fup.innovatech.luma.data.remote.review.ClinicalReviewRepository
import co.edu.fup.innovatech.luma.data.remote.review.ReviewServiceResult
import co.edu.fup.innovatech.luma.data.remote.review.UnconfiguredClinicalReviewRepository
import co.edu.fup.innovatech.luma.domain.model.ReviewDraft
import co.edu.fup.innovatech.luma.domain.model.ReviewQueueFilter
import co.edu.fup.innovatech.luma.domain.model.ReviewableCaseSummary
import co.edu.fup.innovatech.luma.domain.model.RoleFeature
import co.edu.fup.innovatech.luma.domain.model.UserSession
import co.edu.fup.innovatech.luma.domain.model.canAccess
import kotlinx.coroutines.launch

private enum class SpecialistTab(val label: String, val icon: ImageVector) {
    QUEUE("Cola", Icons.AutoMirrored.Outlined.List),
    REVIEWED("Revisados", Icons.Outlined.CheckCircle),
    PROFILE("Perfil", Icons.Outlined.PersonOutline),
}

@Composable
fun SpecialistHomeScreen(
    session: UserSession,
    isOidcAuthenticated: Boolean,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    reviewRepository: ClinicalReviewRepository = UnconfiguredClinicalReviewRepository,
) {
    val coroutineScope = rememberCoroutineScope()
    var selectedTab by remember { mutableStateOf(SpecialistTab.QUEUE) }
    var filter by remember { mutableStateOf(ReviewQueueFilter()) }
    var reloadTrigger by remember { mutableIntStateOf(0) }
    var queueState by remember { mutableStateOf<ReviewQueueUiState>(ReviewQueueUiState.Loading) }

    var selectedCase by remember { mutableStateOf<ReviewableCaseSummary?>(null) }
    var activeDraft by remember { mutableStateOf<ReviewDraft?>(null) }
    var submissionState by remember {
        mutableStateOf<ReviewSubmissionUiState>(ReviewSubmissionUiState.Idle)
    }

    LaunchedEffect(session.userId, session.role, isOidcAuthenticated, reloadTrigger) {
        if (!session.role.canAccess(RoleFeature.REVIEW_CASES)) {
            queueState = ReviewQueueUiState.ForbiddenRole
            return@LaunchedEffect
        }
        queueState = ReviewQueueUiState.Loading
        queueState = when (val result = reviewRepository.fetchPendingQueue()) {
            is ReviewServiceResult.Success -> ReviewQueueUiState.Ready(result.data)
            ReviewServiceResult.ServiceNotConnected -> ReviewQueueUiState.ServiceNotConnected
            ReviewServiceResult.Unauthorized -> ReviewQueueUiState.SignInRequired
            ReviewServiceResult.Forbidden -> ReviewQueueUiState.ForbiddenRole
            is ReviewServiceResult.Failure -> ReviewQueueUiState.Error(result.message)
        }
    }

    val openCase = selectedCase
    val openDraft = activeDraft
    if (openCase != null && openDraft != null) {
        CaseReviewDetailScreen(
            caseSummary = openCase,
            draft = openDraft,
            submissionState = submissionState,
            onDraftChange = { updated ->
                activeDraft = updated
                if (submissionState is ReviewSubmissionUiState.Error) {
                    submissionState = ReviewSubmissionUiState.Idle
                }
            },
            onSubmit = {
                val draftToSubmit = activeDraft ?: return@CaseReviewDetailScreen
                if (!draftToSubmit.canSubmit) return@CaseReviewDetailScreen
                submissionState = ReviewSubmissionUiState.Submitting
                coroutineScope.launch {
                    when (val result = reviewRepository.submitReview(draftToSubmit)) {
                        is ReviewServiceResult.Success -> {
                            submissionState = ReviewSubmissionUiState.Saved(result.data)
                            val current = queueState
                            if (current is ReviewQueueUiState.Ready) {
                                queueState = ReviewQueueUiState.Ready(
                                    current.allCases.filterNot { it.caseId == openCase.caseId },
                                )
                            }
                            selectedCase = null
                            activeDraft = null
                            submissionState = ReviewSubmissionUiState.Idle
                        }
                        ReviewServiceResult.ServiceNotConnected -> {
                            submissionState = ReviewSubmissionUiState.Error(
                                "El servicio de revisiones aún no está conectado (Sprint 2).",
                            )
                        }
                        ReviewServiceResult.Unauthorized -> {
                            submissionState = ReviewSubmissionUiState.Error(
                                "Tu sesión expiró. Inicia sesión de nuevo para guardar.",
                            )
                        }
                        ReviewServiceResult.Forbidden -> {
                            submissionState = ReviewSubmissionUiState.Error(
                                "Tu cuenta no tiene permisos para registrar revisiones.",
                            )
                        }
                        is ReviewServiceResult.Failure -> {
                            submissionState = ReviewSubmissionUiState.Error(result.message)
                        }
                    }
                }
            },
            onBack = {
                selectedCase = null
                activeDraft = null
                submissionState = ReviewSubmissionUiState.Idle
            },
        )
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "LUMA · Dermatología",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "${session.displayName} · ${session.role.displayName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (isOidcAuthenticated) {
                        TextButton(onClick = onSignOut) { Text("Cerrar sesión") }
                    } else {
                        Text(
                            text = "Perfil de prueba",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                windowInsets = WindowInsets(0.dp),
            ) {
                SpecialistTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        icon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                modifier = Modifier.size(24.dp),
                            )
                        },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        ),
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
        ) {
            when (selectedTab) {
                SpecialistTab.QUEUE -> {
                    ReviewQueueScreen(
                        uiState = queueState,
                        filter = filter,
                        onFilterChange = { filter = it },
                        onSelectCase = { chosen ->
                            selectedCase = chosen
                            activeDraft = createInitialReviewDraft(chosen)
                            submissionState = ReviewSubmissionUiState.Idle
                        },
                        onRetry = { reloadTrigger += 1 },
                        onSignIn = onSignIn,
                    )
                }
                SpecialistTab.REVIEWED -> {
                    Column(modifier = Modifier.padding(16.dp)) {
                        StatusMessageCard(
                            title = "Historial de casos revisados (F2.4)",
                            body = "El historial auditado de revisiones se habilitará al conectar " +
                                "la API de revisiones y cerrar la vista F2.4.",
                        )
                    }
                }
                SpecialistTab.PROFILE -> {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        StatusMessageCard(
                            title = session.displayName,
                            body = if (isOidcAuthenticated) {
                                "Sesión verificada con proveedor OIDC · Rol: ${session.role.displayName}"
                            } else {
                                "Perfil local de desarrollo (sin credenciales de red). " +
                                    "Inicia sesión para operar sobre datos reales."
                            },
                            actionLabel = if (isOidcAuthenticated) "Cerrar sesión" else "Iniciar sesión",
                            onAction = if (isOidcAuthenticated) onSignOut else onSignIn,
                        )
                    }
                }
            }
        }
    }
}