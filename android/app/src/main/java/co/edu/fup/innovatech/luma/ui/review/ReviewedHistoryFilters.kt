package co.edu.fup.innovatech.luma.ui.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.edu.fup.innovatech.luma.data.local.HealthFacility
import co.edu.fup.innovatech.luma.domain.model.FitzpatrickGroup
import co.edu.fup.innovatech.luma.domain.model.LesionClass
import co.edu.fup.innovatech.luma.domain.model.ReviewOutcome
import co.edu.fup.innovatech.luma.ui.admin.DateRangeDialog
import co.edu.fup.innovatech.luma.ui.components.LumaFilterChipButton
import co.edu.fup.innovatech.luma.ui.components.LumaFilterDropdown
import co.edu.fup.innovatech.luma.ui.components.LumaPalette
import co.edu.fup.innovatech.luma.ui.components.LumaSearchableFilter

/**
 * Filtros de Revisados (F2.4), con el estilo de los de "Mis casos" del Promotor.
 * Municipios y puestos de salud salen del catálogo REPS (reps_cauca.json), no de una lista fija.
 */
@Composable
internal fun ReviewedFiltersBar(
    filter: ReviewedHistoryFilter,
    // Calculados fuera de la lista: así no se rehacen cada vez que la barra vuelve a la pantalla.
    municipalities: List<String>,
    facilities: List<HealthFacility>,
    reviewedPerFacility: Map<HealthFacility, Int>,
    onFilterChange: (ReviewedHistoryFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDatePicker by remember { mutableStateOf(false) }

    // Cuadrícula de 2 filas × 3 columnas.
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LumaFilterChipButton(
                text = filter.dateRange?.label() ?: "Fecha",
                active = filter.dateRange != null,
                onClick = { showDatePicker = true },
                fillWidth = true,
                modifier = Modifier.weight(1f),
            )
            LumaSearchableFilter(
                label = "Municipio",
                selectedLabel = filter.municipality,
                options = municipalities.map { it to it },
                selected = filter.municipality,
                searchPlaceholder = "Buscar municipio",
                onSelect = { chosen ->
                    // Una sede de otro municipio ya no aplica.
                    val keepFacility = filter.facility?.takeIf { facility ->
                        chosen == null || catalogFacilities(listOf(facility), chosen).isNotEmpty()
                    }
                    onFilterChange(filter.copy(municipality = chosen, facility = keepFacility))
                },
                modifier = Modifier.weight(1f),
            )
            LumaSearchableFilter(
                label = "Puesto de salud",
                selectedLabel = filter.facility?.let(::shortSiteName),
                options = facilities.map { shortSiteName(it) to it },
                selected = filter.facility,
                searchPlaceholder = "Buscar puesto de salud",
                optionDetail = { facility ->
                    val reviewed = reviewedPerFacility[facility]?.let { count ->
                        if (count == 1) "1 caso revisado" else "$count casos revisados"
                    }
                    listOfNotNull(facilityMunicipality(facility), reviewed).joinToString(" · ").ifEmpty { null }
                },
                onSelect = { chosen -> onFilterChange(filter.copy(facility = chosen)) },
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LumaFilterDropdown(
                label = "Clasificación",
                selectedLabel = filter.finalLabel?.displayLabel(),
                options = listOf<Pair<String, LesionClass?>>("Todas" to null) +
                    LesionClass.entries.map { it.displayLabel() to it },
                selected = filter.finalLabel,
                onSelect = { onFilterChange(filter.copy(finalLabel = it)) },
                fillWidth = true,
                modifier = Modifier.weight(1f),
            )
            LumaFilterDropdown(
                label = "Resultado",
                selectedLabel = filter.outcome?.filterLabel(),
                options = listOf<Pair<String, ReviewOutcome?>>("Todos" to null) +
                    ReviewOutcome.entries.map { it.filterLabel() to it },
                selected = filter.outcome,
                onSelect = { onFilterChange(filter.copy(outcome = it)) },
                fillWidth = true,
                modifier = Modifier.weight(1f),
            )
            LumaFilterDropdown(
                label = "Tono de piel",
                selectedLabel = filter.fitzpatrickGroup?.let { "Fitzpatrick ${it.code}" },
                options = listOf<Pair<String, FitzpatrickGroup?>>("Todos" to null) +
                    FitzpatrickGroup.entries.map { "Fitzpatrick ${it.code}" to it },
                selected = filter.fitzpatrickGroup,
                onSelect = { onFilterChange(filter.copy(fitzpatrickGroup = it)) },
                fillWidth = true,
                modifier = Modifier.weight(1f),
            )
        }
        if (filter.activeCount > 0) {
            TextButton(
                onClick = { onFilterChange(ReviewedHistoryFilter()) },
                modifier = Modifier.align(Alignment.End),
            ) {
                Text("Limpiar filtros", color = LumaPalette.Danger, fontWeight = FontWeight.SemiBold)
            }
        }
    }

    if (showDatePicker) {
        DateRangeDialog(
            initial = filter.dateRange,
            onDismiss = { showDatePicker = false },
            onConfirm = {
                showDatePicker = false
                onFilterChange(filter.copy(dateRange = it))
            },
        )
    }
}

private fun ReviewOutcome.filterLabel(): String =
    if (this == ReviewOutcome.CONFIRMED) "Confirmados" else "Corregidos"
