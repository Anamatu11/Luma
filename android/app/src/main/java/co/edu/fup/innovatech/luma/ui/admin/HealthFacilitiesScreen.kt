package co.edu.fup.innovatech.luma.ui.admin

import androidx.compose.material.icons.outlined.KeyboardArrowDown
import co.edu.fup.innovatech.luma.ui.components.LumaCard
import co.edu.fup.innovatech.luma.ui.components.LumaPalette
import co.edu.fup.innovatech.luma.ui.components.LumaSectionTitle
import co.edu.fup.innovatech.luma.ui.components.LumaProgressBar
import co.edu.fup.innovatech.luma.ui.components.LumaPrimaryButton
import co.edu.fup.innovatech.luma.ui.components.LumaSecondaryButton
import co.edu.fup.innovatech.luma.ui.components.pullUp
import androidx.compose.foundation.shape.RoundedCornerShape
import co.edu.fup.innovatech.luma.ui.components.LumaHeaderTitle
import co.edu.fup.innovatech.luma.ui.components.bleedHorizontal
import co.edu.fup.innovatech.luma.ui.components.LumaCardShape
import co.edu.fup.innovatech.luma.ui.components.lumaCard
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.ui.graphics.vector.ImageVector
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.TextButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import co.edu.fup.innovatech.luma.data.remote.admin.FacilitySummary
import co.edu.fup.innovatech.luma.data.remote.admin.FacilitySummaryRepository
import co.edu.fup.innovatech.luma.data.remote.admin.FacilitySummaryResult
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

// Paleta de referencia validada (skill dataviz): serie y pista neutra.
private val SeriesBlue = Color(0xFF257DE0)
private val Track = Color(0xFFE7E7E7)
private val CardOutline = Color(0xFFE1E4E8)
private val SpanishCo: Locale = Locale.forLanguageTag("es-CO")

/** Rango de fechas de consulta de F3.2, en días locales completos (ambos incluidos). */
internal data class DateRange(val from: LocalDate, val to: LocalDate) {
    init {
        require(!to.isBefore(from)) { "La fecha final no puede ser anterior a la inicial" }
    }

    /** Desde el inicio del primer día hasta el último instante del día final, en [zone]. */
    fun toInstants(zone: ZoneId): Pair<Instant, Instant> =
        from.atStartOfDay(zone).toInstant() to to.plusDays(1).atStartOfDay(zone).toInstant().minusMillis(1)

    /** Texto corto para el filtro; el año solo aparece si no es el año en curso. */
    fun label(currentYear: Int = LocalDate.now().year): String {
        val short = DateTimeFormatter.ofPattern("d MMM", SpanishCo)
        val long = DateTimeFormatter.ofPattern("d MMM yy", SpanishCo)
        val format = if (from.year == currentYear && to.year == currentYear) short else long
        return "${from.format(format)} – ${to.format(format)}".replace(".", "")
    }

    companion object {
        fun lastDays(days: Long, today: LocalDate) = DateRange(today.minusDays(days - 1), today)

        /** Fechas que entrega el DateRangePicker (medianoche UTC del día elegido). */
        fun fromPickerMillis(startMillis: Long, endMillis: Long) = DateRange(
            Instant.ofEpochMilli(startMillis).atZone(ZoneOffset.UTC).toLocalDate(),
            Instant.ofEpochMilli(endMillis).atZone(ZoneOffset.UTC).toLocalDate(),
        )
    }
}

private sealed interface FacilitiesState {
    data object Loading : FacilitiesState
    data class Loaded(val groups: List<MunicipalityGroup>, val totals: Totals, val uniquePeopleLabel: String) :
        FacilitiesState
    data class Message(val text: String, val canRetry: Boolean) : FacilitiesState
}

/** F3.2: casos por municipio y Puesto de Salud, solo para el Administrador. */
@Composable
fun HealthFacilitiesScreen(
    repository: FacilitySummaryRepository?,
    modifier: Modifier = Modifier,
) {
    var fromDay by rememberSaveable { mutableStateOf(LocalDate.now().minusDays(29).toEpochDay()) }
    var toDay by rememberSaveable { mutableStateOf(LocalDate.now().toEpochDay()) }
    val range = DateRange(LocalDate.ofEpochDay(fromDay), LocalDate.ofEpochDay(toDay))
    var showDatePicker by remember { mutableStateOf(false) }
    var municipality by rememberSaveable { mutableStateOf<String?>(null) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    var reloads by remember { mutableIntStateOf(0) }
    var state by remember { mutableStateOf<FacilitiesState>(FacilitiesState.Loading) }

    LaunchedEffect(fromDay, toDay, reloads, repository) {
        if (repository == null) {
            state = FacilitiesState.Message("Configura la URL de la API para ver los Puestos de Salud.", false)
            return@LaunchedEffect
        }
        state = FacilitiesState.Loading
        val (receivedFrom, receivedTo) = range.toInstants(ZoneId.systemDefault())
        state = when (val result = repository.load(receivedFrom, receivedTo)) {
            is FacilitySummaryResult.Loaded -> FacilitiesState.Loaded(
                groups = groupByMunicipality(result.facilities),
                totals = Totals.of(result.facilities),
                uniquePeopleLabel = result.facilities.firstOrNull()?.uniquePeopleLabel ?: "No disponible",
            )
            FacilitySummaryResult.SignInRequired -> FacilitiesState.Message(
                "Inicia sesión con una cuenta de Administrador para ver las métricas. " +
                    "Los perfiles de prueba no consultan la API.",
                canRetry = false,
            )
            FacilitySummaryResult.Forbidden -> FacilitiesState.Message(
                "Tu cuenta no tiene permiso de Administrador en LUMA.",
                canRetry = false,
            )
            is FacilitySummaryResult.Unavailable -> FacilitiesState.Message(result.message, canRetry = true)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        LumaHeaderTitle(
            title = "Puestos de Salud",
            modifier = Modifier.bleedHorizontal(20.dp),
            extendBelow = 40.dp,
            bottomPadding = 44.dp,
        )
        val municipalities = remember { CAUCA_MUNICIPALITIES.values.sortedWith(SpanishCollator) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().pullUp(46.dp)) {
            FilterField(
                label = "Fechas",
                value = range.label(),
                icon = Icons.Outlined.CalendarMonth,
                onClick = { showDatePicker = true },
                modifier = Modifier.weight(1f),
            )
            MunicipalityFilter(
                selected = municipality,
                municipalities = municipalities,
                onSelect = {
                    municipality = it
                    showAll = false
                },
                modifier = Modifier.weight(1f),
            )
        }
        if (showDatePicker) {
            DateRangeDialog(
                initial = range,
                onDismiss = { showDatePicker = false },
                onConfirm = { selected ->
                    fromDay = selected.from.toEpochDay()
                    toDay = selected.to.toEpochDay()
                    showDatePicker = false
                },
            )
        }

        when (val current = state) {
            FacilitiesState.Loading -> CircularProgressIndicator(color = LumaPalette.Navy)
            is FacilitiesState.Message -> {
                LumaCard {
                    Text(current.text, style = MaterialTheme.typography.bodyMedium, color = LumaPalette.Muted)
                    if (current.canRetry) {
                        LumaPrimaryButton("Reintentar", onClick = { reloads++ }, height = 46.dp)
                    }
                }
            }
            is FacilitiesState.Loaded -> {
                val visible = visibleGroups(current.groups, municipality, showAll)
                val selectedTotals = if (municipality == null) {
                    current.totals
                } else {
                    current.groups.firstOrNull { it.municipality == municipality }?.totals
                        ?: Totals(0, 0, 0, 0, 0)
                }
                SummaryCard(selectedTotals, current.uniquePeopleLabel)
                if (visible.isEmpty()) {
                    Text(
                        if (municipality == null) "No hay casos recibidos entre estas fechas."
                        else "No hay casos de $municipality entre estas fechas.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LumaPalette.Muted,
                    )
                } else {
                    LumaSectionTitle(
                        when {
                            municipality != null -> "Sedes de $municipality"
                            current.groups.size > TOP_MUNICIPALITIES && !showAll ->
                                "Municipios con más casos"
                            else -> "Por municipio"
                        },
                    )
                    visible.forEach { group ->
                        MunicipalityCard(group, startExpanded = municipality != null)
                    }
                    if (municipality == null && current.groups.size > TOP_MUNICIPALITIES) {
                        TextButton(onClick = { showAll = !showAll }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                            Text(
                                if (showAll) "Ver solo los $TOP_MUNICIPALITIES con más casos"
                                else "Ver los ${current.groups.size} municipios",
                                color = LumaPalette.Navy,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                LumaSecondaryButton("Actualizar", onClick = { reloads++ }, height = 46.dp, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun SummaryCard(totals: Totals, uniquePeopleLabel: String) {
    Card(
        shape = LumaCardShape,
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth().lumaCard(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BigNumber(totals.received, "Casos recibidos", Modifier.weight(1f))
                BigNumber(totals.pendingReview, "Pendientes de revisión", Modifier.weight(1f))
                BigNumber(totals.reviewed, "Validados por dermatólogo", Modifier.weight(1f))
            }
            ReviewedBar(reviewed = totals.reviewed, received = totals.received)
            HorizontalDivider(color = LumaPalette.Divider)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    Icons.Outlined.Info,
                    contentDescription = null,
                    tint = LumaPalette.Navy,
                    modifier = Modifier.size(20.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "Personas atendidas: $uniquePeopleLabel",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = LumaPalette.Navy,
                    )
                    Text(
                        "Un caso no equivale a una persona: una misma persona puede tener varios casos. " +
                            "Se mostrará cuando exista un método anonimizado aprobado.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LumaPalette.Muted,
                    )
                }
            }
        }
    }
}

@Composable
private fun BigNumber(value: Int, label: String, modifier: Modifier = Modifier) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Text(number(value), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = LumaPalette.Navy)
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = LumaPalette.Muted,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

/** Barra de avance: casos validados sobre casos recibidos. */
@Composable
private fun ReviewedBar(reviewed: Int, received: Int) {
    val fraction = if (received == 0) 0f else reviewed.toFloat() / received
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LumaProgressBar(
            fraction = fraction,
            modifier = Modifier.semantics { contentDescription = "$reviewed de $received casos validados" },
        )
        Text(
            if (received == 1) {
                "${number(reviewed)} de 1 caso ya fue validado"
            } else {
                "${number(reviewed)} de ${number(received)} casos ya fueron validados"
            },
            style = MaterialTheme.typography.bodySmall,
            color = LumaPalette.Muted,
        )
    }
}

@Composable
private fun MunicipalityCard(group: MunicipalityGroup, startExpanded: Boolean = false) {
    var expanded by rememberSaveable(group.municipality, startExpanded) { mutableStateOf(startExpanded) }
    Card(
        shape = LumaCardShape,
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth().lumaCard(),
    ) {
        Column(
            modifier = Modifier
                .clickable { expanded = !expanded }
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        group.municipality,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = LumaPalette.Navy,
                    )
                    Text(
                        "${group.facilities.size} ${if (group.facilities.size == 1) "sede" else "sedes"} · " +
                            plural(group.totals.received, "caso", "casos"),
                        style = MaterialTheme.typography.bodySmall,
                        color = LumaPalette.Muted,
                    )
                }
                Icon(
                    if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (expanded) "Ocultar sedes" else "Ver sedes",
                    tint = LumaPalette.Navy,
                )
            }
            CountsLine(group.totals.pendingReview, group.totals.reviewed)
            ReviewedBar(reviewed = group.totals.reviewed, received = group.totals.received)
            if (expanded) {
                group.facilities.forEach { facility ->
                    HorizontalDivider(color = LumaPalette.Divider)
                    FacilityDetail(facility)
                }
            }
        }
    }
}

@Composable
private fun FacilityDetail(facility: FacilitySummary) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            facility.healthFacility,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        facility.healthFacilityCode?.let {
            Text(
                "Código REPS $it",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            "${plural(facility.received, "recibido", "recibidos")} · " +
                "${plural(facility.pendingReview, "pendiente", "pendientes")} · " +
                plural(facility.reviewed, "validado", "validados"),
            style = MaterialTheme.typography.bodySmall,
        )
        if (facility.reviewed > 0) {
            Text(
                "El dermatólogo confirmó el resultado del modelo en ${number(facility.confirmed)} " +
                    "y lo corrigió en ${number(facility.corrected)}.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CountsLine(pending: Int, reviewed: Int) {
    Text(
        "${plural(pending, "pendiente", "pendientes")} de revisión · ${plural(reviewed, "validado", "validados")}",
        style = MaterialTheme.typography.bodyMedium,
    )
}

internal const val ALL_MUNICIPALITIES = "Todos los municipios"
internal const val TOP_MUNICIPALITIES = 3

/** Municipios a mostrar: el elegido, o los 3 con más casos salvo que se pidan todos. */
internal fun visibleGroups(
    groups: List<MunicipalityGroup>,
    municipality: String?,
    showAll: Boolean,
): List<MunicipalityGroup> = when {
    municipality != null -> groups.filter { it.municipality == municipality }
    showAll -> groups
    else -> groups.take(TOP_MUNICIPALITIES)
}

private val SpanishCollator: Comparator<String> = Comparator { a, b ->
    java.text.Collator.getInstance(SpanishCo).compare(a, b)
}

/** Campo compacto de filtro: etiqueta pequeña y valor, se abre al tocarlo. */
@Composable
private fun FilterField(
    label: String,
    value: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .lumaCard(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = "$label: $value. Toca para cambiar." },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = LumaPalette.Muted)
                Text(
                    value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = LumaPalette.Navy,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(icon, contentDescription = null, tint = LumaPalette.Navy, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun MunicipalityFilter(
    selected: String?,
    municipalities: List<String>,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        FilterField(
            label = "Municipio",
            value = selected ?: "Todos",
            icon = Icons.Outlined.KeyboardArrowDown,
            onClick = { open = true },
            modifier = Modifier.fillMaxWidth(),
        )
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            containerColor = Color.White,
            modifier = Modifier.heightIn(max = 360.dp),
        ) {
            DropdownMenuItem(
                text = { Text(ALL_MUNICIPALITIES, fontWeight = FontWeight.Medium) },
                onClick = {
                    open = false
                    onSelect(null)
                },
            )
            HorizontalDivider()
            municipalities.forEach { name ->
                DropdownMenuItem(
                    text = { Text(name) },
                    onClick = {
                        open = false
                        onSelect(name)
                    },
                )
            }
        }
    }
}

/** Calendario de rango de fechas; también lo usa Revisados (sin rango previo, [initial] es null). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DateRangeDialog(
    initial: DateRange?,
    onDismiss: () -> Unit,
    onConfirm: (DateRange) -> Unit,
) {
    val pickerState = rememberDateRangePickerState(
        initialSelectedStartDateMillis = initial?.from?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
        initialSelectedEndDateMillis = initial?.to?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
    )
    val start = pickerState.selectedStartDateMillis
    val end = pickerState.selectedEndDateMillis
    val colors = DatePickerDefaults.colors(
        containerColor = Color.White,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        headlineContentColor = MaterialTheme.colorScheme.onSurface,
        dayInSelectionRangeContainerColor = MaterialTheme.colorScheme.primaryContainer,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        colors = colors,
        confirmButton = {
            TextButton(
                onClick = { if (start != null && end != null) onConfirm(DateRange.fromPickerMillis(start, end)) },
                enabled = start != null && end != null,
            ) { Text("Aplicar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    ) {
        DateRangePicker(
            state = pickerState,
            colors = colors,
            title = {
                Text(
                    "Elige desde y hasta qué fecha",
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 4.dp),
                )
            },
            headline = {
                Text(
                    pickerHeadline(start, end),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                )
            },
            showModeToggle = false,
            modifier = Modifier.weight(1f).background(Color.White),
        )
    }
}

/** Rango elegido en el calendario, o qué falta por elegir. */
internal fun pickerHeadline(startMillis: Long?, endMillis: Long?): String {
    val format = DateTimeFormatter.ofPattern("d MMM yyyy", SpanishCo)
    fun day(millis: Long) = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
        .format(format).replace(".", "")
    return when {
        startMillis == null -> "Elige la fecha inicial"
        endMillis == null -> "${day(startMillis)} – elige la final"
        else -> "${day(startMillis)} – ${day(endMillis)}"
    }
}

internal fun plural(value: Int, singular: String, pluralForm: String): String =
    "${number(value)} ${if (value == 1) singular else pluralForm}"

private fun number(value: Int): String = NumberFormat.getIntegerInstance(SpanishCo).format(value)
