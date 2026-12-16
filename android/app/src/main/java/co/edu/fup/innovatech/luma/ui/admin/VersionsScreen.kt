package co.edu.fup.innovatech.luma.ui.admin

import co.edu.fup.innovatech.luma.ui.components.LumaCard
import co.edu.fup.innovatech.luma.ui.components.LumaPalette
import co.edu.fup.innovatech.luma.ui.components.LumaSectionTitle
import co.edu.fup.innovatech.luma.ui.components.LumaStatusChip
import co.edu.fup.innovatech.luma.ui.components.LumaTag
import co.edu.fup.innovatech.luma.ui.components.LumaInfoNote
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import co.edu.fup.innovatech.luma.ui.components.LumaHeaderTitle
import co.edu.fup.innovatech.luma.ui.components.bleedHorizontal
import co.edu.fup.innovatech.luma.ui.components.LumaCardShape
import co.edu.fup.innovatech.luma.ui.components.lumaCard
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.edu.fup.innovatech.luma.ml.InvalidModelCardException
import co.edu.fup.innovatech.luma.ui.panel.fitzpatrickGroup
import co.edu.fup.innovatech.luma.ui.panel.perHundred
import co.edu.fup.innovatech.luma.ui.panel.skinToneName
import co.edu.fup.innovatech.luma.ui.review.fitzpatrickSwatchColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

private val StatusGood = Color(0xFF0AAC23)
private val StatusCritical = Color(0xFFDC3C3D)
private val CardOutline = Color(0xFFE1E4E8)
private val SwatchOutline = Color(0xFFB9C0C6)
private val SpanishCo: Locale = Locale.forLanguageTag("es-CO")

private sealed interface VersionsState {
    data object Loading : VersionsState
    data class Loaded(val installed: List<InstalledModel>, val history: ModelHistory) : VersionsState
    data class Failed(val message: String) : VersionsState
}

/** Versiones del modelo: lo que usa la app y el historial de la Compuerta. */
@Composable
fun VersionsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var state by remember { mutableStateOf<VersionsState>(VersionsState.Loading) }
    LaunchedEffect(Unit) {
        state = try {
            withContext(Dispatchers.IO) {
                fun read(name: String) = context.assets.open(name).bufferedReader(Charsets.UTF_8).use { it.readText() }
                VersionsState.Loaded(
                    installed = listOf(
                        parseInstalledModel("Clasificador de lesiones", read("model_card.json")),
                        parseInstalledModel("Detector de piel", read("skin_detector_card.json")),
                    ),
                    history = parseModelHistory(read("model_history.json")),
                )
            }
        } catch (error: IOException) {
            VersionsState.Failed("No se encontraron las tarjetas de los modelos instalados.")
        } catch (error: InvalidModelCardException) {
            VersionsState.Failed("Una tarjeta de modelo no es válida: ${error.message}")
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        LumaHeaderTitle(
            title = "Versiones del modelo",
            modifier = Modifier.bleedHorizontal(20.dp),
            extendBelow = 0.dp,
            bottomPadding = 26.dp,
        )
        when (val current = state) {
            VersionsState.Loading -> Text("Cargando…", color = LumaPalette.Muted)
            is VersionsState.Failed -> LumaCard { Text(current.message, color = MaterialTheme.colorScheme.error) }
            is VersionsState.Loaded -> {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LumaSectionTitle("En uso en la app")
                    Text(
                        "Estos son los modelos con los que el celular analiza las fotos, sin internet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LumaPalette.Muted,
                    )
                }
                current.installed.forEach { InstalledModelCard(it) }

                LumaSectionTitle("Historial de la Compuerta de equidad", modifier = Modifier.padding(top = 8.dp))
                Text(
                    "Antes de usarse, cada modelo se revisa: solo se aprueba si detecta al menos 75 de cada 100 " +
                        "lesiones malignas en cada tono de piel y la diferencia entre tonos no supera 10 puntos.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LumaPalette.Muted,
                )
                current.history.note?.let { note ->
                    Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                current.history.versions.forEach { HistoryCard(it) }
                PendingPublicationNote()
            }
        }
    }
}

@Composable
private fun WhiteCard(content: @Composable () -> Unit) {
    Card(
        shape = LumaCardShape,
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth().lumaCard(),
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InstalledModelCard(model: InstalledModel) {
    WhiteCard {
        Text(model.kind, style = MaterialTheme.typography.labelMedium, color = LumaPalette.Muted)
        Text(model.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = LumaPalette.Navy)
        LumaStatusChip(
            text = if (model.approved) "Aprobado por la Compuerta" else "Bloqueado por la Compuerta",
            good = model.approved,
        )
        Text(model.gateReason, style = MaterialTheme.typography.bodySmall)
        Text(
            listOfNotNull(
                "Fecha: ${dateLabel(model.date)}",
                model.sizeMb?.let { "Tamaño: ${decimal(it)} MB" },
            ).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = LumaPalette.Muted,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Resultados posibles:", style = MaterialTheme.typography.bodySmall, color = LumaPalette.Muted)
            model.outputs.forEach { LumaTag(it) }
        }
    }
}

@Composable
private fun HistoryCard(version: ModelVersion) {
    WhiteCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(version.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = LumaPalette.Navy)
                Text(dateLabel(version.date), style = MaterialTheme.typography.bodySmall, color = LumaPalette.Muted)
            }
            if (version.inUse) LumaTag("En uso")
        }
        LumaStatusChip(text = if (version.approved) "Aprobado" else "Bloqueado", good = version.approved)
        Text(version.plainReason, style = MaterialTheme.typography.bodyMedium)
        Text(
            "De cada 100 lesiones malignas, detecta:",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            version.sensitivity.forEach { (group, value) -> ToneValue(group, value, Modifier.weight(1f)) }
        }
        version.gap?.let {
            Text(
                "Diferencia entre tonos: ${decimal(it * 100)} puntos (límite 10)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            "Evaluación: ${version.evaluation}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ToneValue(group: String, value: Float, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.semantics { contentDescription = "${skinToneName(group)}: ${perHundred(value)} de cada 100" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .background(fitzpatrickGroup(group)?.let(::fitzpatrickSwatchColor) ?: Color.LightGray, CircleShape)
                .border(1.dp, SwatchOutline, CircleShape),
        )
        Column {
            Text("${perHundred(value)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = LumaPalette.Navy)
            Text(skinToneName(group).removePrefix("Piel "), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun GateStatus(approved: Boolean, label: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (approved) Icons.Outlined.CheckCircle else Icons.Outlined.RemoveCircleOutline,
            contentDescription = null,
            tint = if (approved) StatusGood else StatusCritical,
            modifier = Modifier.size(20.dp),
        )
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun PendingPublicationNote() {
    LumaInfoNote(
        "La publicación de nuevas versiones desde el servidor estará disponible con el despliegue en " +
            "Huawei Cloud. Mientras tanto, el modelo aprobado viaja dentro de la app.",
    )
}

/** "2026-12-14" → "14 dic 2026". */
internal fun dateLabel(isoDate: String): String = try {
    LocalDate.parse(isoDate).format(DateTimeFormatter.ofPattern("d MMM yyyy", SpanishCo)).replace(".", "")
} catch (error: DateTimeParseException) {
    isoDate
}

private fun decimal(value: Float): String =
    NumberFormat.getNumberInstance(SpanishCo).apply {
        minimumFractionDigits = 1
        maximumFractionDigits = 1
    }.format(value)
