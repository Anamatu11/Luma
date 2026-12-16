package co.edu.fup.innovatech.luma.ui.promoter

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import co.edu.fup.innovatech.luma.ui.components.LumaHeaderTitle
import co.edu.fup.innovatech.luma.ui.components.LumaPalette
import co.edu.fup.innovatech.luma.ui.components.LumaPrimaryButton
import co.edu.fup.innovatech.luma.ui.components.LumaSecondaryButton
import co.edu.fup.innovatech.luma.ui.components.bleedHorizontal
import co.edu.fup.innovatech.luma.ui.components.lumaCard
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.HideImage
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import co.edu.fup.innovatech.luma.data.local.RoomCaseQueue
import co.edu.fup.innovatech.luma.data.remote.AccessTokenProvider
import co.edu.fup.innovatech.luma.data.remote.LumaCasesRepository
import co.edu.fup.innovatech.luma.data.remote.PromoterCaseStatus
import co.edu.fup.innovatech.luma.data.remote.PromoterCaseSummary
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

private val Navy = LumaPalette.Navy
private val CardOutline = LumaPalette.Outline
private val MutedText = LumaPalette.Muted
private val ReviewContainer = Color(0xFFFFF1D6)
private val ReviewContent = Color(0xFF6B4A00)
private val ReviewDot = Color(0xFFE0A100)
private val ValidatedContainer = Color(0xFFE1F1E6)
private val ValidatedContent = Color(0xFF1D5B33)
private val ValidatedDot = Color(0xFF1FA463)

/** Cuántos casos muestra la lista: solo los más recientes, para no saturar la pantalla. */
internal const val RECENT_CASES_LIMIT = 3

internal data class CaseFilters(
    val query: String = "",
    /** Día de captura en la zona horaria del teléfono; null = cualquier fecha. */
    val date: LocalDate? = null,
    val bodyZone: String? = null,
    val status: PromoterCaseStatus? = null,
)

/**
 * Búsqueda por nombre (solo los guardados en este teléfono), código o centro de salud, más
 * los tres filtros; devuelve los [limit] casos más recientes. Las fechas ilegibles van al final.
 */
internal fun filterCases(
    cases: List<PromoterCaseSummary>,
    filters: CaseFilters,
    zone: ZoneId = ZoneId.systemDefault(),
    limit: Int = RECENT_CASES_LIMIT,
    patientNames: Map<String, String> = emptyMap(),
): List<PromoterCaseSummary> {
    val query = filters.query.trim()
    return cases
        .filter { case ->
            val matchesQuery = query.isEmpty() ||
                case.id.contains(query, ignoreCase = true) ||
                case.healthFacility.contains(query, ignoreCase = true) ||
                patientNames[case.id]?.contains(query, ignoreCase = true) == true
            val matchesZone = filters.bodyZone == null || case.bodyZone == filters.bodyZone
            val matchesStatus = filters.status == null || case.status == filters.status
            val matchesDate = filters.date == null ||
                parseInstant(case.capturedAt)?.atZone(zone)?.toLocalDate() == filters.date
            matchesQuery && matchesZone && matchesStatus && matchesDate
        }
        .sortedByDescending { parseInstant(it.capturedAt) ?: Instant.MIN }
        .take(limit)
}

private fun parseInstant(isoDateTime: String): Instant? =
    try {
        OffsetDateTime.parse(isoDateTime).toInstant()
    } catch (error: DateTimeParseException) {
        null
    }

private val BODY_ZONES = listOf("HEAD_NECK", "TRUNK", "RIGHT_ARM", "LEFT_ARM", "RIGHT_LEG", "LEFT_LEG")

private sealed interface MyCasesUiState {
    data object Loading : MyCasesUiState
    data object Empty : MyCasesUiState
    data object SignInRequired : MyCasesUiState
    data object ApiNotConfigured : MyCasesUiState
    data class Loaded(
        val cases: List<PromoterCaseSummary>,
        /** Nombres por id de caso, leídos solo de este teléfono. */
        val patientNames: Map<String, String>,
    ) : MyCasesUiState
    data class Error(val message: String, val requiresSignIn: Boolean = false) : MyCasesUiState
}

@Composable
internal fun MyCasesTab(
    isOidcAuthenticated: Boolean,
    casesRepository: LumaCasesRepository?,
    accessTokenProvider: AccessTokenProvider?,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var retry by remember { mutableStateOf(0) }
    var casesState by remember { mutableStateOf<MyCasesUiState>(MyCasesUiState.Loading) }
    var query by rememberSaveable { mutableStateOf("") }
    var dateFilter by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var zoneFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var statusFilter by rememberSaveable { mutableStateOf<PromoterCaseStatus?>(null) }
    var openCaseId by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val localStore = remember(context) { RoomCaseQueue(context) }

    LaunchedEffect(retry, isOidcAuthenticated, casesRepository, accessTokenProvider) {
        if (!isOidcAuthenticated || accessTokenProvider == null) {
            casesState = MyCasesUiState.SignInRequired
            return@LaunchedEffect
        }
        val repository = casesRepository
        if (repository == null) {
            casesState = MyCasesUiState.ApiNotConfigured
            return@LaunchedEffect
        }

        casesState = MyCasesUiState.Loading
        try {
            val accessToken = accessTokenProvider.freshAccessToken()
            val cases = repository.myCases(accessToken)
            casesState = if (cases.isEmpty()) {
                MyCasesUiState.Empty
            } else {
                // Si la base local no abre, la lista se muestra igual, solo sin nombres.
                val names = try {
                    localStore.patientNames(cases.map { it.id })
                } catch (error: CancellationException) {
                    throw error
                } catch (error: RuntimeException) {
                    emptyMap()
                }
                MyCasesUiState.Loaded(cases, names)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: HttpException) {
            casesState = when (error.code()) {
                401 -> MyCasesUiState.Error(
                    "La sesión expiró o fue rechazada. Inicia sesión de nuevo.",
                    requiresSignIn = true,
                )
                403 -> MyCasesUiState.Error("Esta cuenta no tiene permiso para consultar casos.")
                else -> MyCasesUiState.Error("El API respondió con un error (${error.code()}).")
            }
        } catch (error: IOException) {
            casesState = MyCasesUiState.Error(
                "No fue posible conectar con el API. Verifica tu conexión e inténtalo otra vez.",
            )
        }
    }

    val loaded = casesState as? MyCasesUiState.Loaded
    val openCase = openCaseId?.let { id -> loaded?.cases?.firstOrNull { it.id == id } }
    if (openCase != null && casesRepository != null && accessTokenProvider != null) {
        BackHandler { openCaseId = null }
        MyCaseDetail(
            case = openCase,
            patientName = loaded?.patientNames?.get(openCase.id),
            casesRepository = casesRepository,
            accessTokenProvider = accessTokenProvider,
            onBack = { openCaseId = null },
            modifier = modifier,
        )
        return
    }

    val visibleCases = loaded?.let {
        filterCases(
            it.cases,
            CaseFilters(query, dateFilter, zoneFilter, statusFilter),
            patientNames = it.patientNames,
        )
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LumaHeaderTitle(
            title = "Mis casos",
            subtitle = when {
                visibleCases.isNullOrEmpty() -> null
                visibleCases.size == 1 -> "Mostrando el caso más reciente"
                else -> "Mostrando los ${visibleCases.size} casos más recientes"
            },
            extendBelow = 30.dp,
            bottomPadding = 14.dp,
        )
        Column(
            modifier = Modifier.weight(1f).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        when (val currentState = casesState) {
            MyCasesUiState.Loading -> MessageCard("Cargando casos…")
            MyCasesUiState.Empty -> MessageCard("Aún no tienes casos enviados al servidor.")
            MyCasesUiState.SignInRequired -> MessageCard(
                "Inicia sesión con una cuenta habilitada para consultar tus casos.",
            ) {
                PrimaryButton("Iniciar sesión", onSignIn)
            }
            MyCasesUiState.ApiNotConfigured -> MessageCard("El API de LUMA no está configurado en esta versión.")
            is MyCasesUiState.Error -> MessageCard(currentState.message, isError = true) {
                if (currentState.requiresSignIn) {
                    PrimaryButton("Iniciar sesión", onSignIn)
                } else {
                    LumaSecondaryButton("Reintentar", onClick = { retry++ }, height = 44.dp)
                }
            }
            is MyCasesUiState.Loaded -> {
                SearchField(query = query, onQueryChange = { query = it })
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChipButton(
                        text = dateFilter?.format(DATE_FORMAT) ?: "Fecha",
                        active = dateFilter != null,
                        onClick = { showDatePicker = true },
                    )
                    FilterDropdown(
                        label = "Zona del cuerpo",
                        selectedLabel = zoneFilter?.let(::bodyZoneLabel),
                        options = listOf("Todas" to null) + BODY_ZONES.map { bodyZoneLabel(it) to it },
                        selected = zoneFilter,
                        onSelect = { zoneFilter = it },
                    )
                    FilterDropdown(
                        label = "Estado",
                        selectedLabel = statusFilter?.toDisplayLabel(),
                        options = listOf("Todos" to null) +
                            PromoterCaseStatus.entries.map { it.toDisplayLabel() to it },
                        selected = statusFilter,
                        onSelect = { statusFilter = it },
                    )
                }
                if (showDatePicker) {
                    CaseDatePickerDialog(
                        initialDate = dateFilter,
                        onConfirm = {
                            dateFilter = it
                            showDatePicker = false
                        },
                        onDismiss = { showDatePicker = false },
                    )
                }
                if (visibleCases.isNullOrEmpty()) {
                    MessageCard("Ningún caso coincide con la búsqueda o los filtros.")
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        // Margen lateral para que la sombra de las tarjetas no se corte.
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                        modifier = Modifier.weight(1f).bleedHorizontal(16.dp),
                    ) {
                        items(visibleCases, key = { it.id }) { case ->
                            MyCaseCard(
                                case = case,
                                patientName = currentState.patientNames[case.id],
                                onClick = { openCaseId = case.id },
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    Box(modifier = Modifier.fillMaxWidth().lumaCard(RoundedCornerShape(18.dp))) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Outlined.Search, contentDescription = null, tint = MutedText, modifier = Modifier.size(22.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        "Buscar por nombre, código o centro de salud",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(Navy),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "Buscar por nombre, código o centro de salud" },
                )
            }
        }
    }
}

@Composable
private fun <T> FilterDropdown(
    label: String,
    selectedLabel: String?,
    options: List<Pair<String, T>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilterChipButton(
            text = selectedLabel ?: label,
            active = selectedLabel != null,
            onClick = { expanded = true },
        )
        DropdownMenu(
            containerColor = Color.White,expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (optionLabel, value) ->
                DropdownMenuItem(
                    text = { Text(optionLabel) },
                    trailingIcon = if (value == selected) {
                        { Icon(Icons.Outlined.Check, contentDescription = "Seleccionado", tint = Navy) }
                    } else {
                        null
                    },
                    onClick = {
                        onSelect(value)
                        expanded = false
                    },
                )
            }
        }
    }
}

/** Botón de filtro: siempre blanco; con un valor elegido, el texto pasa a azul y negrita. */
@Composable
private fun FilterChipButton(text: String, active: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = Color.White,
        contentColor = if (active) Navy else MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, if (active) Navy else CardOutline),
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            )
            Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

/** Calendario para elegir el día de captura; no deja elegir días futuros. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CaseDatePickerDialog(
    initialDate: LocalDate?,
    onConfirm: (LocalDate?) -> Unit,
    onDismiss: () -> Unit,
) {
    val today = LocalDate.now()
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialDate?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
        yearRange = (today.year - 5)..today.year,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                !utcMillisToLocalDate(utcTimeMillis).isAfter(today)

            override fun isSelectableYear(year: Int): Boolean = year <= today.year
        },
    )
    val pickerColors = DatePickerDefaults.colors(
        containerColor = Color.White,
        selectedDayContainerColor = Navy,
        todayDateBorderColor = Navy,
        todayContentColor = Navy,
        selectedYearContainerColor = Navy,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        colors = pickerColors,
        confirmButton = {
            TextButton(
                onClick = { onConfirm(pickerState.selectedDateMillis?.let(::utcMillisToLocalDate)) },
            ) { Text("Aceptar", color = Navy) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onConfirm(null) }) { Text("Quitar filtro", color = Navy) }
                TextButton(onClick = onDismiss) { Text("Cancelar", color = Navy) }
            }
        },
    ) {
        DatePicker(
            state = pickerState,
            colors = pickerColors,
            title = {
                Text(
                    "Fecha de captura",
                    modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp),
                )
            },
        )
    }
}

/** El DatePicker trabaja en medianoche UTC; esto lo devuelve como día calendario. */
private fun utcMillisToLocalDate(utcMillis: Long): LocalDate =
    Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()

@Composable
private fun MyCaseCard(case: PromoterCaseSummary, patientName: String?, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .lumaCard(elevation = 6.dp)
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = patientName ?: "Caso ${case.id.take(8)}",
                color = Navy,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            if (patientName != null) {
                Text(
                    text = "Caso ${case.id.take(8)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedText,
                )
            }
            Text(
                text = case.healthFacility.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MutedText,
                lineHeight = 14.sp,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${bodyZoneLabel(case.bodyZone)} · ${predictedClassLabel(case.predictedClass)}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    if (case.imageAvailable) Icons.Outlined.Image else Icons.Outlined.HideImage,
                    contentDescription = if (case.imageAvailable) "Imagen disponible" else "Sin imagen",
                    tint = MutedText,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusPill(case.status)
                Spacer(Modifier.weight(1f))
                Text(
                    localDateTimeLabel(case.capturedAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedText,
                )
            }
            case.suggestedAction?.let { SuggestedActionPill(it) }
        }
    }
}

@Composable
internal fun StatusPill(status: PromoterCaseStatus) {
    val (container, content, dot) = when (status) {
        PromoterCaseStatus.SUBMITTED -> Triple(ReviewContainer, ReviewContent, ReviewDot)
        PromoterCaseStatus.REVIEWED -> Triple(ValidatedContainer, ValidatedContent, ValidatedDot)
    }
    Surface(shape = RoundedCornerShape(50), color = container, contentColor = content) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.size(6.dp).background(dot, CircleShape))
            Text(status.toDisplayLabel(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun MessageCard(
    message: String,
    isError: Boolean = false,
    action: (@Composable () -> Unit)? = null,
) {
    Box(modifier = Modifier.fillMaxWidth().lumaCard()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isError) MaterialTheme.colorScheme.error else MutedText,
            )
            action?.invoke()
        }
    }
}

@Composable
private fun PrimaryButton(text: String, onClick: () -> Unit) {
    LumaPrimaryButton(text, onClick = onClick, height = 46.dp, modifier = Modifier.padding(horizontal = 4.dp))
}

internal fun bodyZoneLabel(bodyZone: String): String = when (bodyZone) {
    "HEAD_NECK" -> "Cabeza y cuello"
    "TRUNK" -> "Tronco"
    "RIGHT_ARM" -> "Brazo derecho"
    "LEFT_ARM" -> "Brazo izquierdo"
    "RIGHT_LEG" -> "Pierna derecha"
    "LEFT_LEG" -> "Pierna izquierda"
    else -> bodyZone
}

internal fun predictedClassLabel(predictedClass: String?): String = when (predictedClass) {
    "MALIGNANT" -> "Posible maligno"
    "BENIGN" -> "Benigno"
    "NON_NEOPLASTIC" -> "No neoplásico"
    null -> "No concluyente"
    else -> predictedClass
}

/** Fecha ISO-8601 de la API mostrada en la zona horaria del teléfono. */
internal fun localDateTimeLabel(isoDateTime: String, zone: ZoneId = ZoneId.systemDefault()): String =
    try {
        OffsetDateTime.parse(isoDateTime).atZoneSameInstant(zone).format(DATE_TIME_FORMAT)
    } catch (error: DateTimeParseException) {
        isoDateTime.replace('T', ' ').take(16)
    }

private val DATE_TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/** Etiquetas acordadas en docs/requisitos/sprint0_contratos.md. */
internal fun PromoterCaseStatus.toDisplayLabel(): String = when (this) {
    PromoterCaseStatus.SUBMITTED -> "En revisión"
    PromoterCaseStatus.REVIEWED -> "Validado por dermatólogo"
}
