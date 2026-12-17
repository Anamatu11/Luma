package co.edu.fup.innovatech.luma.ui.review

import co.edu.fup.innovatech.luma.ui.i18n.UiText
import androidx.annotation.StringRes
import co.edu.fup.innovatech.luma.R
import androidx.compose.ui.res.stringResource
import co.edu.fup.innovatech.luma.ui.components.LumaHeaderTitle
import androidx.compose.foundation.layout.WindowInsets
import co.edu.fup.innovatech.luma.ui.components.LumaHeaderChip
import co.edu.fup.innovatech.luma.ui.components.LumaPalette
import co.edu.fup.innovatech.luma.ui.components.LumaTopBar
import co.edu.fup.innovatech.luma.ui.components.BottomBarItem
import co.edu.fup.innovatech.luma.ui.components.LumaBottomBar
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import co.edu.fup.innovatech.luma.data.local.HealthFacility
import co.edu.fup.innovatech.luma.data.local.loadCaucaHealthFacilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
import co.edu.fup.innovatech.luma.domain.model.ClinicalReview
import co.edu.fup.innovatech.luma.domain.model.ReviewDraft
import co.edu.fup.innovatech.luma.domain.model.ReviewQueueFilter
import co.edu.fup.innovatech.luma.domain.model.ReviewableCaseSummary
import co.edu.fup.innovatech.luma.domain.model.RoleFeature
import co.edu.fup.innovatech.luma.domain.model.UserSession
import co.edu.fup.innovatech.luma.domain.model.canAccess
import kotlinx.coroutines.launch


private enum class SpecialistTab(@StringRes val label: Int, val icon: ImageVector) {
    QUEUE(R.string.specialist_tab_queue, Icons.AutoMirrored.Outlined.List),
    REVIEWED(R.string.specialist_tab_reviewed, Icons.Outlined.CheckCircle),
    PROFILE(R.string.specialist_tab_profile, Icons.Outlined.PersonOutline),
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
    var queuePage by remember { mutableIntStateOf(0) }
    var historyFilter by remember { mutableStateOf(ReviewedHistoryFilter()) }
    // Se conservan al cambiar de pestaña: posición de la lista de Revisados y catálogo REPS.
    val historyListState = rememberLazyListState()
    val context = LocalContext.current
    val facilityCatalog by produceState(initialValue = emptyList<HealthFacility>(), context) {
        value = withContext(Dispatchers.IO) {
            runCatching { loadCaucaHealthFacilities(context) }.getOrDefault(emptyList())
        }
    }
    var queueReloadTrigger by remember { mutableIntStateOf(0) }
    var historyReloadTrigger by remember { mutableIntStateOf(0) }

    var queueState by remember { mutableStateOf<ReviewQueueUiState>(ReviewQueueUiState.Loading) }
    var historyState by remember {
        mutableStateOf<ReviewedHistoryUiState>(ReviewedHistoryUiState.Loading)
    }

    var selectedCase by remember { mutableStateOf<ReviewableCaseSummary?>(null) }
    var activeDraft by remember { mutableStateOf<ReviewDraft?>(null) }
    var confirmedReview by remember { mutableStateOf<ClinicalReview?>(null) }
    var submissionState by remember {
        mutableStateOf<ReviewSubmissionUiState>(ReviewSubmissionUiState.Idle)
    }
    var imageState by remember { mutableStateOf<CaseImageUiState>(CaseImageUiState.NotRequested) }

    LaunchedEffect(session.userId, session.role, isOidcAuthenticated, queueReloadTrigger) {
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

    LaunchedEffect(
        session.userId,
        session.role,
        isOidcAuthenticated,
        selectedTab,
        historyReloadTrigger,
    ) {
        // Revisados lo lista y Perfil lo resume; la Cola no lo necesita.
        if (selectedTab == SpecialistTab.QUEUE) return@LaunchedEffect
        if (!session.role.canAccess(RoleFeature.REVIEW_CASES)) {
            historyState = ReviewedHistoryUiState.ForbiddenRole
            return@LaunchedEffect
        }
        // Si ya hay casos, se siguen mostrando mientras se actualiza: así la lista no se
        // reemplaza por "Consultando…" ni vuelve al inicio cada vez que se entra a la pestaña.
        val previous = historyState as? ReviewedHistoryUiState.Ready
        if (previous == null) historyState = ReviewedHistoryUiState.Loading
        historyState = when (val result = reviewRepository.fetchReviewedHistory()) {
            is ReviewServiceResult.Success -> ReviewedHistoryUiState.Ready(result.data)
            ReviewServiceResult.ServiceNotConnected -> ReviewedHistoryUiState.ServiceNotConnected
            ReviewServiceResult.Unauthorized -> ReviewedHistoryUiState.SignInRequired
            ReviewServiceResult.Forbidden -> ReviewedHistoryUiState.ForbiddenRole
            // Un fallo de red al refrescar no borra lo que ya se estaba viendo.
            is ReviewServiceResult.Failure -> previous ?: ReviewedHistoryUiState.Error(result.message)
        }
    }

    LaunchedEffect(selectedCase?.caseId, selectedCase?.imageAvailable, isOidcAuthenticated) {
        val currentCase = selectedCase
        if (currentCase == null || !currentCase.imageAvailable) {
            imageState = CaseImageUiState.NotRequested
            return@LaunchedEffect
        }
        imageState = CaseImageUiState.Loading
        imageState = when (val result = reviewRepository.fetchCaseImage(currentCase.caseId)) {
            is ReviewServiceResult.Success -> CaseImageUiState.Loaded(result.data)
            ReviewServiceResult.ServiceNotConnected ->
                CaseImageUiState.Unavailable(UiText.of(R.string.review_image_not_connected))
            ReviewServiceResult.Unauthorized ->
                CaseImageUiState.Unavailable(UiText.of(R.string.review_image_sign_in))
            ReviewServiceResult.Forbidden ->
                CaseImageUiState.Unavailable(UiText.of(R.string.review_image_forbidden))
            is ReviewServiceResult.Failure ->
                CaseImageUiState.Unavailable(result.message)
        }
    }

    val savedReview = confirmedReview
    if (savedReview != null) {
        val remainingCases = (queueState as? ReviewQueueUiState.Ready)?.allCases.orEmpty()
        val nextCase = pickNextCaseForReview(remainingCases, filter)
        ReviewConfirmationScreen(
            review = savedReview,
            remainingQueueCount = remainingCases.size,
            hasNextCase = nextCase != null,
            onOpenNextCase = {
                confirmedReview = null
                if (nextCase != null) {
                    selectedCase = nextCase
                    activeDraft = createInitialReviewDraft(nextCase)
                    submissionState = ReviewSubmissionUiState.Idle
                }
            },
            onBackToQueue = {
                confirmedReview = null
                submissionState = ReviewSubmissionUiState.Idle
            },
        )
        return
    }

    val openCase = selectedCase
    val openDraft = activeDraft
    if (openCase != null && openDraft != null) {
        CaseReviewDetailScreen(
            caseSummary = openCase,
            draft = openDraft,
            submissionState = submissionState,
            imageState = imageState,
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
                            val currentQueue = queueState
                            if (currentQueue is ReviewQueueUiState.Ready) {
                                queueState = ReviewQueueUiState.Ready(
                                    currentQueue.allCases.filterNot { it.caseId == openCase.caseId },
                                )
                            }
                            val currentHistory = historyState
                            if (currentHistory is ReviewedHistoryUiState.Ready) {
                                historyState = ReviewedHistoryUiState.Ready(
                                    listOf(result.data) + currentHistory.reviews,
                                )
                            }
                            selectedCase = null
                            activeDraft = null
                            imageState = CaseImageUiState.NotRequested
                            submissionState = ReviewSubmissionUiState.Idle
                            confirmedReview = result.data
                        }
                        ReviewServiceResult.ServiceNotConnected -> {
                            submissionState = ReviewSubmissionUiState.Error(UiText.of(R.string.review_submit_not_connected))
                        }
                        ReviewServiceResult.Unauthorized -> {
                            submissionState = ReviewSubmissionUiState.Error(UiText.of(R.string.review_submit_session_expired))
                        }
                        ReviewServiceResult.Forbidden -> {
                            submissionState = ReviewSubmissionUiState.Error(UiText.of(R.string.review_submit_forbidden))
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
                imageState = CaseImageUiState.NotRequested
                submissionState = ReviewSubmissionUiState.Idle
            },
        )
        return
    }

    Scaffold(
        containerColor = LumaPalette.ScreenBackground,
        // Los márgenes del sistema ya los aplica LumaNavHost; aquí sumarían un espacio extra.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            LumaBottomBar(
                items = SpecialistTab.entries.map { BottomBarItem(stringResource(it.label), it.icon) },
                selectedIndex = selectedTab.ordinal,
                onSelect = { selectedTab = SpecialistTab.entries[it] },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            LumaTopBar {
                LumaHeaderChip(text = stringResource(R.string.specialist_role_chip), dotColor = LumaPalette.Online)
                if (isOidcAuthenticated) {
                    LumaHeaderChip(
                        text = stringResource(R.string.admin_sign_out_chip),
                        icon = Icons.AutoMirrored.Outlined.Logout,
                        description = stringResource(R.string.common_sign_out),
                        onClick = onSignOut,
                    )
                }
            }
            // En Perfil el encabezado se prolonga para que la tarjeta de la cuenta quede encima.
            // El saludo solo va en la Cola; Revisados y Perfil traen su propio encabezado.
            if (selectedTab == SpecialistTab.QUEUE) {
                LumaHeaderTitle(
                    eyebrow = stringResource(R.string.specialist_eyebrow),
                    title = stringResource(R.string.specialist_greeting, session.displayName),
                    extendBelow = 0.dp,
                    bottomPadding = 24.dp,
                )
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (selectedTab) {
                SpecialistTab.QUEUE -> {
                    ReviewQueueScreen(
                        uiState = queueState,
                        filter = filter,
                        // Al cambiar un filtro se vuelve a la primera página.
                        onFilterChange = {
                            filter = it
                            queuePage = 0
                        },
                        catalog = facilityCatalog,
                        page = queuePage,
                        onPageChange = { queuePage = it },
                        onSelectCase = { chosen ->
                            selectedCase = chosen
                            activeDraft = createInitialReviewDraft(chosen)
                            submissionState = ReviewSubmissionUiState.Idle
                        },
                        onRetry = { queueReloadTrigger += 1 },
                        onSignIn = onSignIn,
                    )
                }
                SpecialistTab.REVIEWED -> {
                    ReviewedHistoryScreen(
                        uiState = historyState,
                        filter = historyFilter,
                        onFilterChange = { historyFilter = it },
                        catalog = facilityCatalog,
                        listState = historyListState,
                        onRetry = { historyReloadTrigger += 1 },
                        onSignIn = onSignIn,
                    )
                }
                SpecialistTab.PROFILE -> {
                    SpecialistProfile(
                        session = session,
                        queueState = queueState,
                        historyState = historyState,
                        isOidcAuthenticated = isOidcAuthenticated,
                        onSignIn = onSignIn,
                    )
                }
            }
            }
        }
    }
}
