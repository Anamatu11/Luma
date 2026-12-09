package co.edu.fup.innovatech.luma.ui.review

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import co.edu.fup.innovatech.luma.domain.model.FitzpatrickGroup
import co.edu.fup.innovatech.luma.domain.model.LesionClass
import co.edu.fup.innovatech.luma.domain.model.ReviewQueueFilter
import co.edu.fup.innovatech.luma.domain.model.ReviewQueueSort
import co.edu.fup.innovatech.luma.domain.model.ReviewableCaseSummary
import java.util.Locale

internal val AmberHighPriorityBg = Color(0xFFFFF6E5)
internal val AmberHighPriorityBorder = Color(0xFFC77D1A)
internal val AmberHighPriorityText = Color(0xFF7A4900)
internal val OliveValidatedBg = Color(0xFFEAF3E6)
internal val OliveValidatedText = Color(0xFF2D5A27)

internal fun fitzpatrickSwatchColor(group: FitzpatrickGroup): Color = when (group) {
    FitzpatrickGroup.I_II -> Color(0xFFF2D2B6)
    FitzpatrickGroup.III_IV -> Color(0xFFC68B59)
    FitzpatrickGroup.V_VI -> Color(0xFF5C3A21)
}

@Composable
fun ReviewQueueScreen(
    uiState: ReviewQueueUiState,
    filter: ReviewQueueFilter,
    onFilterChange: (ReviewQueueFilter) -> Unit,
    onSelectCase: (ReviewableCaseSummary) -> Unit,
    onRetry: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visibleCases = when (uiState) {
        is ReviewQueueUiState.Ready -> filterAndSortReviewQueue(uiState.allCases, filter)
        else -> emptyList()
    }
    val hasActiveFilters =
        filter.healthFacility != null ||
            filter.predictedClass != null ||
            filter.fitzpatrickGroup != null

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            QueueCounterHeader(uiState = uiState, visibleCount = visibleCases.size)
        }

        item {
            FilterSectionCard(
                filter = filter,
                onFilterChange = onFilterChange,
            )
        }

        when (uiState) {
            ReviewQueueUiState.Loading -> {
                item {
                    StatusMessageCard(
                        title = "Consultando bandeja de revisión…",
                        body = "Recuperando casos sincronizados desde los puestos de salud.",
                        showProgress = true,
                    )
                }
            }
            ReviewQueueUiState.ServiceNotConnected -> {
                item {
                    StatusMessageCard(
                        title = "Servicio de revisión clínica no conectado",
                        body = "La bandeja mostrará únicamente casos reales sincronizados cuando " +
                            "se conecten los endpoints /api/v1/reviews en el Sprint 2.",
                        actionLabel = "Verificar de nuevo",
                        onAction = onRetry,
                    )
                }
            }
            ReviewQueueUiState.SignInRequired -> {
                item {
                    StatusMessageCard(
                        title = "Sesión OIDC requerida para consultar casos",
                        body = "Estás viendo el diseño en modo de prueba local. Para consultar " +
                            "casos reales del servidor inicia sesión con una cuenta Especialista.",
                        actionLabel = "Iniciar sesión",
                        onAction = onSignIn,
                    )
                }
            }
            ReviewQueueUiState.ForbiddenRole -> {
                item {
                    StatusMessageCard(
                        title = "Acceso restringido",
                        body = "Esta bandeja es exclusiva para cuentas habilitadas con el rol Especialista.",
                    )
                }
            }
            is ReviewQueueUiState.Error -> {
                item {
                    StatusMessageCard(
                        title = "No fue posible cargar la cola",
                        body = uiState.message,
                        actionLabel = "Reintentar",
                        onAction = onRetry,
                    )
                }
            }
            is ReviewQueueUiState.Ready -> {
                if (visibleCases.isEmpty()) {
                    item {
                        if (hasActiveFilters) {
                            StatusMessageCard(
                                title = "Sin coincidencias para estos filtros",
                                body = "Ningún caso pendiente coincide con la combinación actual " +
                                    "de sede, clase predicha y grupo Fitzpatrick.",
                                actionLabel = "Limpiar filtros",
                                onAction = { onFilterChange(ReviewQueueFilter(sortBy = filter.sortBy)) },
                            )
                        } else {
                            StatusMessageCard(
                                title = "No hay casos pendientes por revisar",
                                body = "Cuando un puesto de salud sincronice nuevos casos aparecerán aquí.",
                                actionLabel = "Actualizar",
                                onAction = onRetry,
                            )
                        }
                    }
                } else {
                    items(visibleCases, key = { it.caseId }) { item ->
                        ReviewQueueCaseCard(
                            item = item,
                            onClick = { onSelectCase(item) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueCounterHeader(uiState: ReviewQueueUiState, visibleCount: Int) {
    val subtitle = when (uiState) {
        is ReviewQueueUiState.Ready ->
            if (visibleCount == 1) "1 caso por revisar" else "$visibleCount casos por revisar"
        ReviewQueueUiState.Loading -> "Cargando cola…"
        ReviewQueueUiState.ServiceNotConnected -> "Sin conexión al servicio de revisiones"
        ReviewQueueUiState.SignInRequired -> "Modo vista previa sin datos remotos"
        ReviewQueueUiState.ForbiddenRole -> "Permiso insuficiente"
        is ReviewQueueUiState.Error -> "Error de conexión"
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = "Cola de revisión",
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
private fun FilterSectionCard(
    filter: ReviewQueueFilter,
    onFilterChange: (ReviewQueueFilter) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterGroupLabel("Sede")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = filter.healthFacility == null,
                        onClick = { onFilterChange(filter.copy(healthFacility = null)) },
                        label = { Text("Todas") },
                    )
                }
                items(CAUCA_FILTER_FACILITIES) { facility ->
                    FilterChip(
                        selected = filter.healthFacility == facility,
                        onClick = { onFilterChange(filter.copy(healthFacility = facility)) },
                        label = { Text(facility) },
                    )
                }
            }

            FilterGroupLabel("Clase predicha")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = filter.predictedClass == null,
                        onClick = { onFilterChange(filter.copy(predictedClass = null)) },
                        label = { Text("Todas") },
                    )
                }
                items(LesionClass.entries) { lesion ->
                    FilterChip(
                        selected = filter.predictedClass == lesion,
                        onClick = { onFilterChange(filter.copy(predictedClass = lesion)) },
                        label = { Text(lesion.displayLabel()) },
                    )
                }
            }

            FilterGroupLabel("Tono de piel (Fitzpatrick)")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = filter.fitzpatrickGroup == null,
                        onClick = { onFilterChange(filter.copy(fitzpatrickGroup = null)) },
                        label = { Text("Todos") },
                    )
                }
                items(FitzpatrickGroup.entries) { group ->
                    FilterChip(
                        selected = filter.fitzpatrickGroup == group,
                        onClick = { onFilterChange(filter.copy(fitzpatrickGroup = group)) },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(fitzpatrickSwatchColor(group)),
                            )
                        },
                        label = { Text(group.code) },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                FilterGroupLabel("Ordenar por")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = filter.sortBy == ReviewQueueSort.PRIORITY,
                        onClick = { onFilterChange(filter.copy(sortBy = ReviewQueueSort.PRIORITY)) },
                        label = { Text("Prioridad") },
                    )
                    FilterChip(
                        selected = filter.sortBy == ReviewQueueSort.RECEIVED_DATE,
                        onClick = {
                            onFilterChange(filter.copy(sortBy = ReviewQueueSort.RECEIVED_DATE))
                        },
                        label = { Text("Fecha") },
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterGroupLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.Medium,
    )
}

@Composable
private fun ReviewQueueCaseCard(
    item: ReviewableCaseSummary,
    onClick: () -> Unit,
) {
    val isHighPriority = item.predictedClass == LesionClass.MALIGNANT
    val borderColor = if (isHighPriority) AmberHighPriorityBorder else MaterialTheme.colorScheme.outline
    val predictionText = if (item.predictedClass != null) {
        val score = formatProbabilityEs(item.classScores[item.predictedClass])
        "${item.predictedClass.displayLabel()} $score"
    } else {
        val topScore = formatProbabilityEs(item.classScores[LesionClass.MALIGNANT])
        "No concluyente (Maligno $topScore)"
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, borderColor),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.healthFacility,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "#${item.caseId.take(4).uppercase(Locale.ROOT)} · ${item.receivedAt.take(10)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = if (isHighPriority) AmberHighPriorityBg else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(4.dp),
                ) {
                    Text(
                        text = predictionText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isHighPriority) AmberHighPriorityText else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }

                val fitzText = item.preliminaryFitzpatrick?.let { "Fitzpatrick ${it.code}" }
                    ?: "Fitzpatrick por validar"
                Row(verticalAlignment = Alignment.CenterVertically) {
                    item.preliminaryFitzpatrick?.let { group ->
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(fitzpatrickSwatchColor(group)),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = fitzText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(
                text = "${item.bodyZone.displayLabel()} · ${item.evolution.displayLabel()} · " +
                    formatApproximateAge(item.approxAge, item.approxAgeUnit),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun StatusMessageCard(
    title: String,
    body: String,
    showProgress: Boolean = false,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (showProgress) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}

internal fun formatProbabilityEs(value: Float): String =
    String.format(Locale("es", "CO"), "%.2f", value)