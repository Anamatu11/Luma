package co.edu.fup.innovatech.luma.ui.admin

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
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Versiones del modelo", style = MaterialTheme.typography.headlineSmall)
        when (val current = state) {
            VersionsState.Loading -> Text("Cargando…")
            is VersionsState.Failed -> Text(current.message, color = MaterialTheme.colorScheme.error)
            is VersionsState.Loaded -> {
                Text("En uso en la app", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Estos son los modelos con los que el celular analiza las fotos, sin internet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                current.installed.forEach { InstalledModelCard(it) }

                Text(
                    "Historial de la Compuerta de equidad",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Text(
                    "Antes de usarse, cada modelo se revisa: solo se aprueba si detecta al menos 75 de cada 100 " +
                        "lesiones malignas en cada tono de piel y la diferencia entre tonos no supera 10 puntos.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, CardOutline),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

@Composable
private fun InstalledModelCard(model: InstalledModel) {
    WhiteCard {
        Text(model.kind, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(model.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        GateStatus(
            approved = model.approved,
            label = if (model.approved) "Aprobado por la Compuerta" else "Bloqueado por la Compuerta",
        )
        Text(model.gateReason, style = MaterialTheme.typography.bodySmall)
        Text(
            listOfNotNull(
                "Fecha: ${dateLabel(model.date)}",
                model.sizeMb?.let { "Tamaño: ${decimal(it)} MB" },
            ).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "Resultados posibles: ${model.outputs.joinToString(", ")}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HistoryCard(version: ModelVersion) {
    WhiteCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(version.name, style = MaterialTheme.typography.titleMedium)
                Text(dateLabel(version.date), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (version.inUse) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = RoundedCornerShape(50),
                ) {
                    Text("En uso", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                }
            }
        }
        GateStatus(approved = version.approved, label = if (version.approved) "Aprobado" else "Bloqueado")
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
            Text("${perHundred(value)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Text(
            "La publicación de nuevas versiones desde el servidor estará disponible con el despliegue en " +
                "Huawei Cloud. Mientras tanto, el modelo aprobado viaja dentro de la app.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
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
