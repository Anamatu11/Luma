package co.edu.fup.innovatech.luma.ui.components

import co.edu.fup.innovatech.luma.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.ui.window.Dialog
import java.text.Normalizer
import java.util.Locale
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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

/*
 * Controles de búsqueda y filtro compartidos por "Mis casos" (Promotor) y "Revisados" (Revisor).
 */

/** Buscador en tarjeta blanca con lupa y texto guía. */
@Composable
fun LumaSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxWidth().lumaCard(RoundedCornerShape(18.dp))) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Outlined.Search, contentDescription = null, tint = LumaPalette.Muted, modifier = Modifier.size(22.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        placeholder,
                        style = MaterialTheme.typography.bodyLarge,
                        color = LumaPalette.Muted,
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
                    cursorBrush = SolidColor(LumaPalette.Navy),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = placeholder },
                )
            }
        }
    }
}

/** Botón de filtro con menú desplegable; marca con un check la opción elegida. */
@Composable
fun <T> LumaFilterDropdown(
    label: String,
    selectedLabel: String?,
    options: List<Pair<String, T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = false,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        LumaFilterChipButton(
            text = selectedLabel ?: label,
            active = selectedLabel != null,
            onClick = { expanded = true },
            fillWidth = fillWidth,
        )
        DropdownMenu(
            containerColor = Color.White,
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 420.dp),
        ) {
            options.forEach { (optionLabel, value) ->
                DropdownMenuItem(
                    text = { Text(optionLabel, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                    trailingIcon = if (value == selected) {
                        { Icon(Icons.Outlined.Check, contentDescription = stringResource(R.string.filter_selected), tint = LumaPalette.Navy) }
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

/**
 * Botón de filtro para listas largas (municipios, puestos de salud): abre una ventana con
 * buscador. "Todos" va siempre primero; [optionDetail] añade un texto secundario por opción.
 */
@Composable
fun <T> LumaSearchableFilter(
    label: String,
    selectedLabel: String?,
    options: List<Pair<String, T>>,
    selected: T?,
    onSelect: (T?) -> Unit,
    searchPlaceholder: String,
    modifier: Modifier = Modifier,
    allLabel: String = stringResource(R.string.filter_all),
    optionDetail: ((T) -> String?)? = null,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        LumaFilterChipButton(
            text = selectedLabel ?: label,
            active = selectedLabel != null,
            onClick = { open = true },
            fillWidth = true,
        )
    }
    if (!open) return

    var query by remember { mutableStateOf("") }
    val normalizedQuery = normalizeForSearch(query)
    // Busca en el nombre y en el texto secundario (p. ej. el municipio de una sede).
    val visible = options.filter { (optionLabel, value) ->
        normalizedQuery.isEmpty() ||
            normalizeForSearch("$optionLabel ${optionDetail?.invoke(value).orEmpty()}").contains(normalizedQuery)
    }
    fun choose(value: T?) {
        open = false
        onSelect(value)
    }

    Dialog(onDismissRequest = { open = false }) {
        Surface(shape = RoundedCornerShape(24.dp), color = Color.White) {
            Column(
                modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = LumaPalette.Navy,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                LumaSearchField(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = searchPlaceholder,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp)) {
                    if (normalizedQuery.isEmpty()) {
                        item {
                            SearchableOption(allLabel, null, isSelected = selected == null, onClick = { choose(null) })
                            HorizontalDivider(color = LumaPalette.Divider)
                        }
                    }
                    items(visible) { (optionLabel, value) ->
                        SearchableOption(
                            text = optionLabel,
                            detail = optionDetail?.invoke(value),
                            isSelected = value == selected,
                            onClick = { choose(value) },
                        )
                    }
                    if (visible.isEmpty()) {
                        item {
                            Text(
                                stringResource(R.string.filter_no_results, query),
                                style = MaterialTheme.typography.bodyMedium,
                                color = LumaPalette.Muted,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                            )
                        }
                    }
                }
                TextButton(
                    onClick = { open = false },
                    modifier = Modifier.align(Alignment.End).padding(end = 8.dp),
                ) { Text(stringResource(R.string.filter_close)) }
            }
        }
    }
}

@Composable
private fun SearchableOption(text: String, detail: String?, isSelected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isSelected) LumaPalette.Navy else MaterialTheme.colorScheme.onSurface,
            )
            if (detail != null) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = LumaPalette.Muted)
            }
        }
        if (isSelected) {
            Icon(Icons.Outlined.Check, contentDescription = stringResource(R.string.filter_selected), tint = LumaPalette.Navy)
        }
    }
}

/**
 * Botón de filtro: siempre blanco; con un valor elegido, el texto pasa a azul y negrita.
 * Con [fillWidth] ocupa todo su espacio (para la cuadrícula de filtros) y admite dos líneas.
 */
@Composable
fun LumaFilterChipButton(
    text: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showArrow: Boolean = true,
    contentColor: Color? = null,
    fillWidth: Boolean = false,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(if (fillWidth) 18.dp else 50.dp),
        color = Color.White,
        contentColor = contentColor ?: if (active) LumaPalette.Navy else MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, if (active) LumaPalette.Navy else LumaPalette.Outline),
        shadowElevation = 1.dp,
        modifier = if (fillWidth) modifier.fillMaxWidth().height(56.dp) else modifier,
    ) {
        Row(
            modifier = Modifier.padding(
                start = if (fillWidth) 10.dp else 14.dp,
                end = if (!showArrow) 14.dp else if (fillWidth) 4.dp else 10.dp,
                top = 6.dp,
                bottom = 6.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (fillWidth) 2.dp else 4.dp),
        ) {
            Text(
                text,
                // En la cuadrícula, letra algo más compacta para que "Clasificación" no se parta.
                style = if (fillWidth) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = if (fillWidth) 2 else 1,
                overflow = TextOverflow.Ellipsis,
                // Un nombre largo (p. ej. una sede del REPS) no estira el botón más de lo legible.
                modifier = if (fillWidth) Modifier.weight(1f) else Modifier.widthIn(max = 220.dp),
            )
            if (showArrow) {
                Icon(
                    Icons.Outlined.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier.size(if (fillWidth) 16.dp else 18.dp),
                )
            }
        }
    }
}

/** Minúsculas y sin tildes, para buscar "popayan" y encontrar "Popayán". */
private fun normalizeForSearch(value: String): String =
    Normalizer.normalize(value.trim(), Normalizer.Form.NFD)
        .replace("\\p{Mn}+".toRegex(), "")
        .lowercase(Locale.ROOT)

/** Paginación: "Anterior · Página 1 de 3 · Siguiente". Solo se muestra si hay más de una página. */
@Composable
fun LumaPager(
    page: Int,
    pageCount: Int,
    onPageChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (pageCount <= 1) return
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        LumaFilterChipButton(
            text = stringResource(R.string.pager_previous),
            active = false,
            showArrow = false,
            onClick = { if (page > 0) onPageChange(page - 1) },
            contentColor = if (page > 0) LumaPalette.Navy else LumaPalette.Muted,
        )
        Text(
            stringResource(R.string.pager_page, page + 1, pageCount),
            style = MaterialTheme.typography.labelLarge,
            color = LumaPalette.Muted,
        )
        LumaFilterChipButton(
            text = stringResource(R.string.pager_next),
            active = false,
            showArrow = false,
            onClick = { if (page < pageCount - 1) onPageChange(page + 1) },
            contentColor = if (page < pageCount - 1) LumaPalette.Navy else LumaPalette.Muted,
        )
    }
}
