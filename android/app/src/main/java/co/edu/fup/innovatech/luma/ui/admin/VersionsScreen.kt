package co.edu.fup.innovatech.luma.ui.admin

import co.edu.fup.innovatech.luma.ui.panel.skinToneShortName
import co.edu.fup.innovatech.luma.ui.i18n.rememberCardTexts
import co.edu.fup.innovatech.luma.ui.i18n.CardTexts
import androidx.annotation.StringRes
import co.edu.fup.innovatech.luma.R
import androidx.compose.ui.res.stringResource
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

private sealed interface VersionsState {
    data object Loading : VersionsState
    data class Loaded(val installed: List<InstalledModel>, val history: ModelHistory) : VersionsState
    data class Failed(@StringRes val message: Int, val detail: String? = null) : VersionsState
}

/** Versiones del modelo: lo que usa la app y el historial de la Compuerta. */
@Composable
fun VersionsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val cardTexts = rememberCardTexts()
    val classifierKind = stringResource(R.string.versions_kind_classifier)
    val detectorKind = stringResource(R.string.versions_kind_detector)
    var state by remember { mutableStateOf<VersionsState>(VersionsState.Loading) }
    LaunchedEffect(Unit) {
        state = try {
            withContext(Dispatchers.IO) {
                fun read(name: String) = context.assets.open(name).bufferedReader(Charsets.UTF_8).use { it.readText() }
                VersionsState.Loaded(
                    installed = listOf(
                        parseInstalledModel(classifierKind, read("model_card.json")),
                        parseInstalledModel(detectorKind, read("skin_detector_card.json")),
                    ),
                    history = parseModelHistory(read("model_history.json")),
                )
            }
        } catch (error: IOException) {
            VersionsState.Failed(R.string.versions_cards_missing)
        } catch (error: InvalidModelCardException) {
            VersionsState.Failed(R.string.versions_card_invalid, error.message.orEmpty())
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
            title = stringResource(R.string.versions_title),
            modifier = Modifier.bleedHorizontal(20.dp),
            extendBelow = 0.dp,
            bottomPadding = 26.dp,
        )
        when (val current = state) {
            VersionsState.Loading -> Text(stringResource(R.string.versions_loading), color = LumaPalette.Muted)
            is VersionsState.Failed -> LumaCard {
                Text(
                    current.detail?.let { stringResource(current.message, it) } ?: stringResource(current.message),
                    color = MaterialTheme.colorScheme.error,
                )
            }
            is VersionsState.Loaded -> {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LumaSectionTitle(stringResource(R.string.versions_in_use))
                    Text(
                        stringResource(R.string.versions_in_use_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LumaPalette.Muted,
                    )
                }
                current.installed.forEach { InstalledModelCard(it, cardTexts) }

                LumaSectionTitle(stringResource(R.string.versions_history), modifier = Modifier.padding(top = 8.dp))
                Text(
                    stringResource(R.string.versions_history_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LumaPalette.Muted,
                )
                current.history.note?.let { note ->
                    Text(cardTexts.translate(note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                current.history.versions.forEach { HistoryCard(it, cardTexts) }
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
private fun InstalledModelCard(model: InstalledModel, cardTexts: CardTexts) {
    WhiteCard {
        Text(model.kind, style = MaterialTheme.typography.labelMedium, color = LumaPalette.Muted)
        Text(cardTexts.translate(model.name), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = LumaPalette.Navy)
        LumaStatusChip(
            text = stringResource(if (model.approved) R.string.versions_gate_approved else R.string.versions_gate_blocked),
            good = model.approved,
        )
        Text(cardTexts.translate(model.gateReason), style = MaterialTheme.typography.bodySmall)
        Text(
            listOfNotNull(
                stringResource(R.string.versions_date, dateLabel(model.date)),
                model.sizeMb?.let { stringResource(R.string.versions_size, decimal(it)) },
            ).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = LumaPalette.Muted,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.versions_outputs), style = MaterialTheme.typography.bodySmall, color = LumaPalette.Muted)
            model.outputs.forEach { LumaTag(cardTexts.translate(it)) }
        }
    }
}

@Composable
private fun HistoryCard(version: ModelVersion, cardTexts: CardTexts) {
    WhiteCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(cardTexts.translate(version.name), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = LumaPalette.Navy)
                Text(dateLabel(version.date), style = MaterialTheme.typography.bodySmall, color = LumaPalette.Muted)
            }
            if (version.inUse) LumaTag(stringResource(R.string.versions_tag_in_use))
        }
        LumaStatusChip(
            text = stringResource(if (version.approved) R.string.versions_approved else R.string.versions_blocked),
            good = version.approved,
        )
        Text(cardTexts.translate(version.plainReason), style = MaterialTheme.typography.bodyMedium)
        Text(
            stringResource(R.string.versions_detects_per_100),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            version.sensitivity.forEach { (group, value) -> ToneValue(group, value, Modifier.weight(1f)) }
        }
        version.gap?.let {
            Text(
                stringResource(R.string.versions_gap, decimal(it * 100)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            stringResource(R.string.versions_evaluation, cardTexts.translate(version.evaluation)),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ToneValue(group: String, value: Float, modifier: Modifier = Modifier) {
    val toneName = skinToneName(group)
    val description = stringResource(R.string.versions_tone_value, toneName, perHundred(value))
    Row(
        modifier = modifier.semantics { contentDescription = description },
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
            Text(skinToneShortName(group), style = MaterialTheme.typography.labelSmall)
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
        stringResource(R.string.versions_pending_publication),
    )
}

/** "2026-12-14" → "14 dic 2026" (o "14 Dec 2026" en inglés). */
internal fun dateLabel(isoDate: String, locale: Locale = Locale.getDefault()): String = try {
    LocalDate.parse(isoDate).format(DateTimeFormatter.ofPattern("d MMM yyyy", locale)).replace(".", "")
} catch (error: DateTimeParseException) {
    isoDate
}

private fun decimal(value: Float): String =
    NumberFormat.getNumberInstance(Locale.getDefault()).apply {
        minimumFractionDigits = 1
        maximumFractionDigits = 1
    }.format(value)
