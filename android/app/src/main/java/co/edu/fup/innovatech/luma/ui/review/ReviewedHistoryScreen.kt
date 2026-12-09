package co.edu.fup.innovatech.luma.ui.review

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import co.edu.fup.innovatech.luma.domain.model.ClinicalReview
import co.edu.fup.innovatech.luma.domain.model.ReviewOutcome
import java.util.Locale

@Composable
fun ReviewedHistoryScreen(
    uiState: ReviewedHistoryUiState,
    onRetry: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reviews = (uiState as? ReviewedHistoryUiState.Ready)?.reviews.orEmpty()
    val stats = summarizeReviewedHistory(reviews)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ReviewedHeaderSection(uiState = uiState, stats = stats)
        }

        when (uiState) {
            ReviewedHistoryUiState.Loading -> {
                item {
                    StatusMessageCard(
                        title = "Consultando historial de revisiones…",
                        body = "Recuperando dictámenes registrados en el servidor.",
                        showProgress = true,
                    )
                }
            }
            ReviewedHistoryUiState.ServiceNotConnected -> {
                item {
                    StatusMessageCard(
                        title = "Servicio de historial no conectado",
                        body = "Configura la conexión al API de LUMA para consultar casos revisados.",
                        actionLabel = "Reintentar",
                        onAction = onRetry,
                    )
                }
            }
            ReviewedHistoryUiState.SignInRequired -> {
                item {
                    StatusMessageCard(
                        title = "Sesión OIDC requerida para ver revisados",
                        body = "Inicia sesión con una cuenta Especialista para consultar el historial auditado.",
                        actionLabel = "Iniciar sesión",
                        onAction = onSignIn,
                    )
                }
            }
            ReviewedHistoryUiState.ForbiddenRole -> {
                item {
                    StatusMessageCard(
                        title = "Acceso restringido",
                        body = "El historial de revisiones clínicas solo está disponible para Especialistas.",
                    )
                }
            }
            is ReviewedHistoryUiState.Error -> {
                item {
                    StatusMessageCard(
                        title = "No fue posible cargar el historial",
                        body = uiState.message,
                        actionLabel = "Reintentar",
                        onAction = onRetry,
                    )
                }
            }
            is ReviewedHistoryUiState.Ready -> {
                if (reviews.isEmpty()) {
                    item {
                        StatusMessageCard(
                            title = "Aún no hay casos revisados",
                            body = "Cada caso que valides en la cola aparecerá aquí con su comparación frente al modelo.",
                            actionLabel = "Actualizar",
                            onAction = onRetry,
                        )
                    }
                } else {
                    items(reviews, key = { it.reviewId }) { review ->
                        ReviewedCaseHistoryCard(review = review)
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
) {
    val subtitle = when (uiState) {
        is ReviewedHistoryUiState.Ready -> {
            val casesWord = if (stats.totalCount == 1) "1 caso" else "${stats.totalCount} casos"
            val correctedWord =
                if (stats.correctedCount == 1) "1 corregido" else "${stats.correctedCount} corregidos"
            "$casesWord · $correctedWord"
        }
        ReviewedHistoryUiState.Loading -> "Cargando historial…"
        ReviewedHistoryUiState.ServiceNotConnected -> "Sin conexión al servicio"
        ReviewedHistoryUiState.SignInRequired -> "Modo vista previa sin datos remotos"
        ReviewedHistoryUiState.ForbiddenRole -> "Permiso insuficiente"
        is ReviewedHistoryUiState.Error -> "Error de conexión"
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = "Revisados",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ReviewedCaseHistoryCard(review: ClinicalReview) {
    val isCorrected = review.outcome == ReviewOutcome.CORRECTED
    val borderColor = if (isCorrected) AmberHighPriorityBorder else MaterialTheme.colorScheme.outline

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, borderColor),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "#${review.caseId.take(4).uppercase(Locale.ROOT)} · ${review.healthFacility}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = review.reviewedAt.take(10),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = review.finalLabel.displayLabel(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Surface(
                    color = if (isCorrected) AmberHighPriorityBg else OliveValidatedBg,
                    shape = RoundedCornerShape(4.dp),
                ) {
                    Text(
                        text = review.outcome.displayLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isCorrected) AmberHighPriorityText else OliveValidatedText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(fitzpatrickSwatchColor(review.fitzpatrickGroup)),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = formatReviewComparisonSubtitle(review),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (!review.comment.isNullOrBlank()) {
                Text(
                    text = review.comment,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}