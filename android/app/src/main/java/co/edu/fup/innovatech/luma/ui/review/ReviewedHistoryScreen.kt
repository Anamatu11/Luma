package co.edu.fup.innovatech.luma.ui.review

import androidx.compose.foundation.layout.height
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
            .background(LumaPalette.ScreenBackground),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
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

    Column {
        LumaHeaderTitle(
            eyebrow = SPECIALIST_EYEBROW,
            title = "Revisados",
            subtitle = subtitle,
            modifier = Modifier.bleedHorizontal(16.dp),
            extendBelow = 0.dp,
            bottomPadding = 30.dp,
        )
        Spacer(Modifier.height(22.dp))
    }
}

@Composable
private fun ReviewedCaseHistoryCard(review: ClinicalReview) {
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
                healthFacility = review.healthFacility,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LumaTag(review.finalLabel.displayLabel())
                OutcomeChip(isCorrected = isCorrected, text = review.outcome.displayLabel)
            }
            if (isCorrected) {
                Text(
                    text = "App: ${review.predictedClass?.displayLabel() ?: "No concluyente"} → " +
                        review.finalLabel.displayLabel(),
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
                text = "Caso #${caseId.take(4).uppercase(Locale.ROOT)}",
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
            text = group?.let { "Fitzpatrick ${it.code}" } ?: "Fitzpatrick por validar",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
