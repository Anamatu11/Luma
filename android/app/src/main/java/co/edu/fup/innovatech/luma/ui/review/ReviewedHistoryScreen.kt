package co.edu.fup.innovatech.luma.ui.review

import co.edu.fup.innovatech.luma.ui.i18n.labelRes
import androidx.compose.ui.res.pluralStringResource
import co.edu.fup.innovatech.luma.ui.i18n.asString
import co.edu.fup.innovatech.luma.ui.i18n.UiText
import co.edu.fup.innovatech.luma.R
import androidx.compose.ui.res.stringResource
import co.edu.fup.innovatech.luma.ui.components.LumaTag
import co.edu.fup.innovatech.luma.ui.components.LumaStatusChip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import co.edu.fup.innovatech.luma.domain.model.FitzpatrickGroup
import co.edu.fup.innovatech.luma.ui.components.LumaCardShape
import co.edu.fup.innovatech.luma.ui.components.lumaCard
import co.edu.fup.innovatech.luma.ui.components.LumaHeaderTitle
import co.edu.fup.innovatech.luma.ui.components.LumaPalette
import co.edu.fup.innovatech.luma.ui.components.bleedHorizontal
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.remember
import co.edu.fup.innovatech.luma.data.local.HealthFacility
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import co.edu.fup.innovatech.luma.domain.model.ClinicalReview
import co.edu.fup.innovatech.luma.domain.model.ReviewOutcome
import java.util.Locale

@Composable
internal fun ReviewedHistoryScreen(
    uiState: ReviewedHistoryUiState,
    filter: ReviewedHistoryFilter,
    onFilterChange: (ReviewedHistoryFilter) -> Unit,
    onRetry: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    // Catálogo REPS del Cauca (reps_cauca.json): de ahí salen sedes y municipios de los filtros.
    catalog: List<HealthFacility> = emptyList(),
    // Viene de fuera para que la lista conserve su posición al cambiar de pestaña y volver.
    listState: LazyListState = rememberLazyListState(),
) {
    val allReviews = (uiState as? ReviewedHistoryUiState.Ready)?.reviews.orEmpty()
    val located = remember(allReviews, catalog) { locateReviews(allReviews, catalog) }
    val municipalities = remember(catalog) { catalogMunicipalities(catalog) }
    val reviewedPerFacility = remember(located) {
        located.mapNotNull { it.facility }.groupingBy { it }.eachCount()
    }
    // Primero las sedes con casos revisados (las que sirven para filtrar), luego el resto.
    val facilities = remember(catalog, filter.municipality, reviewedPerFacility) {
        catalogFacilities(catalog, filter.municipality)
            .sortedByDescending { (reviewedPerFacility[it] ?: 0) > 0 }
    }
    val visible = filterReviewedHistory(located, filter)
    val stats = summarizeReviewedHistory(visible.map { it.review })

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(LumaPalette.ScreenBackground),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ReviewedHeaderSection(
                uiState = uiState,
                stats = stats,
                totalCount = allReviews.size,
                isFiltered = filter.activeCount > 0,
            )
        }

        if (allReviews.isNotEmpty()) {
            item {
                ReviewedFiltersBar(
                    filter = filter,
                    municipalities = municipalities,
                    facilities = facilities,
                    reviewedPerFacility = reviewedPerFacility,
                    onFilterChange = onFilterChange,
                )
            }
        }

        when (uiState) {
            ReviewedHistoryUiState.Loading -> {
                item {
                    StatusMessageCard(
                        title = stringResource(R.string.reviewed_loading_title),
                        body = stringResource(R.string.reviewed_loading_body),
                        showProgress = true,
                    )
                }
            }
            ReviewedHistoryUiState.ServiceNotConnected -> {
                item {
                    StatusMessageCard(
                        title = stringResource(R.string.reviewed_not_connected_title),
                        body = stringResource(R.string.reviewed_not_connected_body),
                        actionLabel = stringResource(R.string.queue_retry),
                        onAction = onRetry,
                    )
                }
            }
            ReviewedHistoryUiState.SignInRequired -> {
                item {
                    StatusMessageCard(
                        title = stringResource(R.string.reviewed_sign_in_title),
                        body = stringResource(R.string.reviewed_sign_in_body),
                        actionLabel = stringResource(R.string.specialist_sign_in),
                        onAction = onSignIn,
                    )
                }
            }
            ReviewedHistoryUiState.ForbiddenRole -> {
                item {
                    StatusMessageCard(
                        title = stringResource(R.string.queue_restricted_title),
                        body = stringResource(R.string.reviewed_restricted_body),
                    )
                }
            }
            is ReviewedHistoryUiState.Error -> {
                item {
                    StatusMessageCard(
                        title = stringResource(R.string.reviewed_error_title),
                        body = uiState.message.asString(),
                        actionLabel = stringResource(R.string.queue_retry),
                        onAction = onRetry,
                    )
                }
            }
            is ReviewedHistoryUiState.Ready -> {
                if (allReviews.isNotEmpty() && visible.isEmpty()) {
                    item {
                        StatusMessageCard(
                            title = stringResource(R.string.queue_no_match_title),
                            body = stringResource(R.string.reviewed_no_match_body),
                            actionLabel = stringResource(R.string.queue_clear_filters),
                            onAction = { onFilterChange(ReviewedHistoryFilter()) },
                        )
                    }
                } else if (visible.isEmpty()) {
                    item {
                        StatusMessageCard(
                            title = stringResource(R.string.reviewed_empty_title),
                            body = stringResource(R.string.reviewed_empty_body),
                            actionLabel = stringResource(R.string.queue_refresh),
                            onAction = onRetry,
                        )
                    }
                } else {
                    // Solo los más recientes, para no saturar la pantalla; los filtros llevan al resto.
                    items(
                        mostRecentReviews(visible, REVIEWED_LIST_LIMIT),
                        key = { it.review.reviewId },
                        contentType = { "review" },
                    ) { item ->
                        ReviewedCaseHistoryCard(
                            review = item.review,
                            facilityLabel = item.facilityLabel(),
                        )
                    }
                    if (visible.size > REVIEWED_LIST_LIMIT) {
                        item {
                            Text(
                                text = stringResource(R.string.reviewed_showing_recent, REVIEWED_LIST_LIMIT, visible.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = LumaPalette.Muted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewedHeaderSection(
    uiState: ReviewedHistoryUiState,
    stats: ReviewedHistoryStats,
    totalCount: Int,
    isFiltered: Boolean,
) {
    val subtitle = when (uiState) {
        is ReviewedHistoryUiState.Ready -> {
            val casesWord = if (isFiltered) {
                stringResource(R.string.reviewed_filtered_count, stats.totalCount, totalCount)
            } else {
                pluralStringResource(R.plurals.count_cases, stats.totalCount, stats.totalCount)
            }
            val correctedWord =
                pluralStringResource(R.plurals.reviewed_corrected_count, stats.correctedCount, stats.correctedCount)
            stringResource(R.string.reviewed_summary, casesWord, correctedWord)
        }
        ReviewedHistoryUiState.Loading -> stringResource(R.string.reviewed_loading_short)
        ReviewedHistoryUiState.ServiceNotConnected -> stringResource(R.string.queue_no_service)
        ReviewedHistoryUiState.SignInRequired -> stringResource(R.string.reviewed_preview)
        ReviewedHistoryUiState.ForbiddenRole -> stringResource(R.string.queue_forbidden)
        is ReviewedHistoryUiState.Error -> stringResource(R.string.queue_connection_error)
    }

    Column {
        LumaHeaderTitle(
            eyebrow = stringResource(R.string.specialist_eyebrow),
            title = stringResource(R.string.reviewed_title),
            subtitle = subtitle,
            modifier = Modifier.bleedHorizontal(16.dp),
            extendBelow = 0.dp,
            bottomPadding = 30.dp,
        )
    }
}

@Composable
private fun ReviewedCaseHistoryCard(review: ClinicalReview, facilityLabel: String) {
    val isCorrected = review.outcome == ReviewOutcome.CORRECTED

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = if (isCorrected) BorderStroke(1.5.dp, AmberHighPriorityBorder) else null,
        shape = LumaCardShape,
        modifier = Modifier.fillMaxWidth().lumaCard(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CaseCardHeader(
                caseId = review.caseId,
                date = shortDateLabel(review.reviewedAt),
                healthFacility = facilityLabel,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LumaTag(review.finalLabel.displayLabel())
                OutcomeChip(isCorrected = isCorrected, text = stringResource(review.outcome.labelRes()))
            }
            if (isCorrected) {
                Text(
                    text = stringResource(
                        R.string.review_app_change,
                        review.predictedClass.predictionLabel(),
                        review.finalLabel.displayLabel(),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = LumaPalette.Muted,
                )
            }
            FitzpatrickLine(review.fitzpatrickGroup)

            if (!review.comment.isNullOrBlank()) {
                Text(
                    text = review.comment,
                    style = MaterialTheme.typography.bodySmall,
                    color = LumaPalette.Muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
/** Encabezado común de las tarjetas de caso: "Caso #XXXX", fecha y sede. */
@Composable
internal fun CaseCardHeader(caseId: String, date: String, healthFacility: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.review_case_number, caseId.take(4).uppercase(Locale.ROOT)),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = LumaPalette.Navy,
                modifier = Modifier.weight(1f),
            )
            Text(text = date, style = MaterialTheme.typography.labelMedium, color = LumaPalette.Muted)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                Icons.Outlined.LocationOn,
                contentDescription = null,
                tint = LumaPalette.Muted,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = healthFacility,
                style = MaterialTheme.typography.bodySmall,
                color = LumaPalette.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun OutcomeChip(isCorrected: Boolean, text: String) {
    if (!isCorrected) {
        LumaStatusChip(text = text, good = true)
        return
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(AmberHighPriorityBg)
            .padding(start = 8.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Outlined.Edit, contentDescription = null, tint = AmberHighPriorityText, modifier = Modifier.size(16.dp))
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = AmberHighPriorityText,
        )
    }
}

/** Punto con el color del tono de piel y el grupo Fitzpatrick. */
@Composable
internal fun FitzpatrickLine(group: FitzpatrickGroup?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (group != null) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(fitzpatrickSwatchColor(group)),
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = group?.let { stringResource(R.string.review_fitzpatrick, it.code) } ?: stringResource(R.string.review_fitzpatrick_pending),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
