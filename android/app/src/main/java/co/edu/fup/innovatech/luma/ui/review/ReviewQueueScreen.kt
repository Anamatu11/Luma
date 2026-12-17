package co.edu.fup.innovatech.luma.ui.review

import co.edu.fup.innovatech.luma.ui.components.LumaHeaderTitle
import co.edu.fup.innovatech.luma.ui.components.LumaPalette
import co.edu.fup.innovatech.luma.ui.components.LumaSecondaryButton
import co.edu.fup.innovatech.luma.ui.components.bleedHorizontal
import co.edu.fup.innovatech.luma.ui.components.LumaCardShape
import co.edu.fup.innovatech.luma.ui.components.lumaCard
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
import co.edu.fup.innovatech.luma.domain.model.ReviewableCaseSummary
import java.util.Locale
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import co.edu.fup.innovatech.luma.data.local.HealthFacility
import co.edu.fup.innovatech.luma.ui.admin.DateRange
import co.edu.fup.innovatech.luma.ui.admin.DateRangeDialog
import co.edu.fup.innovatech.luma.ui.components.LumaFilterChipButton
import co.edu.fup.innovatech.luma.ui.components.LumaPager
import co.edu.fup.innovatech.luma.ui.components.LumaSearchableFilter
import kotlinx.coroutines.launch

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
    // Catálogo REPS (reps_cauca.json): municipios del filtro y sede de cada caso.
    catalog: List<HealthFacility> = emptyList(),
    page: Int = 0,
    onPageChange: (Int) -> Unit = {},
) {
    val index = remember(catalog) { FacilityIndex(catalog) }
    val municipalities = remember(catalog) { catalogMunicipalities(catalog) }
    val visibleCases = remember(uiState, filter, index) {
        when (uiState) {
            is ReviewQueueUiState.Ready -> filterAndSortReviewQueue(
                uiState.allCases,
                filter,
                municipalityOf = { index.municipalityOf(index.locate(it.healthFacility, it.healthFacilityCode), it.healthFacilityCode) },
            )
            else -> emptyList()
        }
    }
    val pages = pageCount(visibleCases.size)
    val currentPage = page.coerceIn(0, pages - 1)
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val hasActiveFilters =
        filter.municipality != null ||
            filter.receivedFrom != null ||
            filter.predictedClass != null ||
            filter.fitzpatrickGroup != null

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(LumaPalette.ScreenBackground),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            QueueCounterHeader(uiState = uiState, visibleCount = visibleCases.size)
        }

        item {
            FilterSectionCard(
                filter = filter,
                municipalities = municipalities,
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
                                    "de municipio, fecha, clase predicha y grupo Fitzpatrick.",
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
                    // De a 5 casos por página, del más reciente al más antiguo.
                    items(pageOf(visibleCases, currentPage), key = { it.caseId }, contentType = { "case" }) { item ->
                        val facility = index.locate(item.healthFacility, item.healthFacilityCode)
                        ReviewQueueCaseCard(
                            item = item,
                            facilityLabel = facility?.let {
                                listOfNotNull(index.municipalityOf(it, item.healthFacilityCode), shortSiteName(it))
                                    .joinToString(" · ")
                            } ?: item.healthFacility,
                            onClick = { onSelectCase(item) },
                        )
                    }
                    item {
                        LumaPager(
                            page = currentPage,
                            pageCount = pages,
                            onPageChange = { next ->
                                onPageChange(next)
                                // Vuelve al primer caso de la página (tras el título y los filtros).
                                scope.launch { listState.animateScrollToItem(2) }
                            },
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
        ReviewQueueUiState.ServiceNotConnected -> "Sin conexión al servicio"
        ReviewQueueUiState.SignInRequired -> "Vista previa sin datos"
        ReviewQueueUiState.ForbiddenRole -> "Permiso insuficiente"
        is ReviewQueueUiState.Error -> "Error de conexión"
    }
    // El conteo va al lado del título, en la misma línea.
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 18.dp, start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            "Cola de revisión",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = LumaPalette.Muted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

@Composable
private fun FilterSectionCard(
    filter: ReviewQueueFilter,
    municipalities: List<String>,
    onFilterChange: (ReviewQueueFilter) -> Unit,
) {
    var showDatePicker by remember { mutableStateOf(false) }
    val dateRange = filter.receivedFrom?.let { from -> DateRange(from, filter.receivedTo ?: from) }
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = LumaCardShape,
        modifier = Modifier.fillMaxWidth().lumaCard(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Municipio (con buscador, del catálogo REPS) y fecha de recepción (calendario).
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LumaSearchableFilter(
                    label = "Municipio",
                    selectedLabel = filter.municipality,
                    options = municipalities.map { it to it },
                    selected = filter.municipality,
                    searchPlaceholder = "Buscar municipio",
                    onSelect = { onFilterChange(filter.copy(municipality = it)) },
                    modifier = Modifier.weight(1f),
                )
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LumaFilterChipButton(
                        text = dateRange?.label() ?: "Fecha",
                        active = dateRange != null,
                        onClick = { showDatePicker = true },
                        fillWidth = true,
                        modifier = Modifier.weight(1f),
                    )
                    if (dateRange != null) {
                        IconButton(onClick = { onFilterChange(filter.copy(receivedFrom = null, receivedTo = null)) }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Quitar filtro de fecha", tint = LumaPalette.Muted)
                        }
                    }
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
        }
    }

    if (showDatePicker) {
        DateRangeDialog(
            initial = dateRange,
            onDismiss = { showDatePicker = false },
            onConfirm = {
                showDatePicker = false
                onFilterChange(filter.copy(receivedFrom = it.from, receivedTo = it.to))
            },
        )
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
    facilityLabel: String,
    onClick: () -> Unit,
) {
    val isHighPriority = item.predictedClass == LesionClass.MALIGNANT
    val predictionText = if (item.predictedClass != null) {
        val score = formatProbabilityEs(item.classScores[item.predictedClass])
        "${item.predictedClass.displayLabel()} $score"
    } else {
        val topScore = formatProbabilityEs(item.classScores[LesionClass.MALIGNANT])
        "No concluyente (Maligno $topScore)"
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = if (isHighPriority) BorderStroke(1.5.dp, AmberHighPriorityBorder) else null,
        shape = LumaCardShape,
        modifier = Modifier
            .fillMaxWidth()
            .lumaCard()
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CaseCardHeader(
                caseId = item.caseId,
                date = shortDateLabel(item.receivedAt),
                healthFacility = facilityLabel,
            )
            Text(
                text = predictionText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (isHighPriority) AmberHighPriorityText else LumaPalette.Navy,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (isHighPriority) AmberHighPriorityBg else LumaPalette.SoftNavy)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
            FitzpatrickLine(item.preliminaryFitzpatrick)
            Text(
                text = "${item.bodyZone.displayLabel()} · ${item.evolution.displayLabel()} · " +
                    formatApproximateAge(item.approxAge, item.approxAgeUnit),
                style = MaterialTheme.typography.bodySmall,
                color = LumaPalette.Muted,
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
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = LumaCardShape,
        modifier = Modifier.fillMaxWidth().lumaCard(),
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
                fontWeight = FontWeight.Bold,
                color = LumaPalette.Navy,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(4.dp))
                LumaSecondaryButton(actionLabel, onClick = onAction, height = 44.dp)
            }
        }
    }
}

internal fun formatProbabilityEs(value: Float): String =
    String.format(Locale("es", "CO"), "%.2f", value)