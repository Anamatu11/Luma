package co.edu.fup.innovatech.luma.ui.panel

import co.edu.fup.innovatech.luma.ui.i18n.rememberCardTexts
import androidx.annotation.StringRes
import co.edu.fup.innovatech.luma.R
import androidx.compose.ui.res.stringResource
import co.edu.fup.innovatech.luma.ui.components.LumaCard
import co.edu.fup.innovatech.luma.ui.components.LumaHeaderBrush
import co.edu.fup.innovatech.luma.ui.components.LumaPalette
import co.edu.fup.innovatech.luma.ui.components.LumaSecondaryButton
import co.edu.fup.innovatech.luma.ui.components.LumaSectionTitle
import co.edu.fup.innovatech.luma.ui.components.pullUp
import co.edu.fup.innovatech.luma.ui.components.LumaHeaderTitle
import co.edu.fup.innovatech.luma.ui.components.bleedHorizontal
import co.edu.fup.innovatech.luma.ui.components.LumaCardShape
import co.edu.fup.innovatech.luma.ui.components.lumaCard
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.edu.fup.innovatech.luma.domain.model.FitzpatrickGroup
import co.edu.fup.innovatech.luma.ml.InvalidModelCardException
import co.edu.fup.innovatech.luma.ui.review.fitzpatrickSwatchColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

// Paleta de referencia validada (skill dataviz): serie, estado y neutros.
private val SeriesBlue = Color(0xFF257DE0)
private val StatusGood = Color(0xFF0AAC23)
private val StatusCritical = Color(0xFFDC3C3D)
private val Track = LumaPalette.SoftNavy
private val GoodSoft = Color(0xFFE3F5EC)
private val CriticalSoft = Color(0xFFFBE3E1)
private val SwatchOutline = Color(0xFFB9C0C6)
private val CardOutline = Color(0xFFE1E4E8)

private const val EQUITY_CARD_ASSET = "equity_card.json"

private sealed interface PanelState {
    data object Loading : PanelState
    data class Loaded(val card: EquityCard) : PanelState
    data class Failed(@StringRes val message: Int, val detail: String? = null) : PanelState
}

/** F3.1: Panel de Equidad del modelo instalado, en lenguaje sencillo. */
@Composable
fun PanelScreen(
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var state by remember { mutableStateOf<PanelState>(PanelState.Loading) }
    LaunchedEffect(Unit) {
        state = try {
            val json = withContext(Dispatchers.IO) {
                context.assets.open(EQUITY_CARD_ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() }
            }
            PanelState.Loaded(EquityCard.parse(json))
        } catch (error: IOException) {
            PanelState.Failed(R.string.panel_card_missing)
        } catch (error: InvalidModelCardException) {
            PanelState.Failed(R.string.panel_card_invalid, error.message.orEmpty())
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
            title = stringResource(R.string.panel_title),
            modifier = Modifier.bleedHorizontal(20.dp),
            extendBelow = 40.dp,
            bottomPadding = 44.dp,
        )
        when (val current = state) {
            PanelState.Loading -> LumaCard(modifier = Modifier.pullUp(44.dp)) {
                Text(stringResource(R.string.panel_loading), color = LumaPalette.Muted)
            }
            is PanelState.Failed -> LumaCard(modifier = Modifier.pullUp(44.dp)) {
                Text(
                    current.detail?.let { stringResource(current.message, it) } ?: stringResource(current.message),
                    color = MaterialTheme.colorScheme.error,
                )
            }
            is PanelState.Loaded -> EquityContent(current.card)
        }
        if (onBack != null) {
            LumaSecondaryButton(stringResource(R.string.panel_back), onClick = onBack, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun EquityContent(card: EquityCard) {
    VerdictCard(card)
    DetectionSection(card)
    GapSection(card)
    TechnicalDetails(card)
}

/** Respuesta directa a la pregunta que hace el panel. */
@Composable
private fun VerdictCard(card: EquityCard) {
    val lowest = card.groups.minOf { it.sensitivity }
    val highest = card.groups.maxOf { it.sensitivity }
    Card(
        shape = LumaCardShape,
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth().pullUp(44.dp).lumaCard(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.panel_question),
                style = MaterialTheme.typography.bodyMedium,
                color = LumaPalette.Muted,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(if (card.isApproved) GoodSoft else CriticalSoft, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (card.isApproved) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = if (card.isApproved) StatusGood else StatusCritical,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Text(
                    stringResource(if (card.isApproved) R.string.panel_verdict_yes else R.string.panel_verdict_no),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = LumaPalette.Navy,
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                stringResource(R.string.panel_detects_range, perHundred(lowest), perHundred(highest)),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun DetectionSection(card: EquityCard) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
        LumaSectionTitle(stringResource(R.string.panel_detection_title))
        Text(
            stringResource(R.string.panel_detection_body, perHundred(card.minGroupSensitivity)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    card.groups.forEach { group -> GroupDetection(group, card.minGroupSensitivity) }
}

@Composable
private fun GroupDetection(group: GroupEquity, minimum: Float) {
    val meetsMinimum = group.sensitivity >= minimum
    val toneName = skinToneName(group.group)
    val description = stringResource(
        R.string.panel_group_description,
        toneName,
        perHundred(group.sensitivity),
        stringResource(if (meetsMinimum) R.string.panel_meets_minimum_sentence else R.string.panel_misses_minimum_sentence),
    )
    Card(
        shape = LumaCardShape,
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.lumaCard()
            .fillMaxWidth()
            .semantics { contentDescription = description },
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SkinSwatch(group.group)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        toneName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = LumaPalette.Navy,
                    )
                    Text(
                        stringResource(R.string.panel_fitzpatrick, group.group),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        perHundred(group.sensitivity).toString(),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = LumaPalette.Navy,
                    )
                    Text(stringResource(R.string.panel_per_100), style = MaterialTheme.typography.bodySmall, color = LumaPalette.Muted)
                }
            }
            ProportionBar(value = group.sensitivity, minimum = minimum)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("0", style = MaterialTheme.typography.labelSmall, color = LumaPalette.Muted)
                Text("100", style = MaterialTheme.typography.labelSmall, color = LumaPalette.Muted)
            }
            StatusLine(
                good = meetsMinimum,
                text = stringResource(if (meetsMinimum) R.string.panel_meets_minimum else R.string.panel_misses_minimum),
            )
        }
    }
}

/** Barra de 0 a 100 con el mínimo como línea punteada rotulada. */
@Composable
private fun ProportionBar(value: Float, minimum: Float) {
    val referenceColor = LumaPalette.Navy
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.panel_minimum, perHundred(minimum)),
                style = MaterialTheme.typography.labelSmall,
                color = referenceColor,
                modifier = Modifier
                    .fillMaxWidth(minimum.coerceIn(0.1f, 0.95f))
                    .padding(end = 2.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
            )
        }
        Canvas(modifier = Modifier.fillMaxWidth().height(12.dp)) {
            val radius = 6.dp.toPx()
            drawRoundRect(Track, size = size, cornerRadius = CornerRadius(radius, radius))
            val fillWidth = size.width * value.coerceIn(0f, 1f)
            // Extremo de dato redondeado y base recta.
            val path = Path().apply {
                addRoundRect(
                    RoundRect(
                        left = 0f,
                        top = 0f,
                        right = fillWidth,
                        bottom = size.height,
                        topLeftCornerRadius = CornerRadius.Zero,
                        bottomLeftCornerRadius = CornerRadius.Zero,
                        topRightCornerRadius = CornerRadius(radius, radius),
                        bottomRightCornerRadius = CornerRadius(radius, radius),
                    ),
                )
            }
            drawPath(path, LumaHeaderBrush)
            val x = size.width * minimum
            drawLine(
                color = referenceColor,
                start = Offset(x, -4.dp.toPx()),
                end = Offset(x, size.height + 4.dp.toPx()),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
            )
        }
    }
}

@Composable
private fun GapSection(card: EquityCard) {
    val scaleMax = maxOf(card.maxSensitivityGap * 1.5f, card.gap * 1.2f)
    Card(
        shape = LumaCardShape,
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth().lumaCard(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LumaSectionTitle(stringResource(R.string.panel_gap_title))
            Text(
                stringResource(R.string.panel_gap_body, points(card.gap), points(card.maxSensitivityGap)),
                style = MaterialTheme.typography.bodyLarge,
            )
            Canvas(modifier = Modifier.fillMaxWidth().height(12.dp)) {
                val radius = 6.dp.toPx()
                drawRoundRect(Track, size = size, cornerRadius = CornerRadius(radius, radius))
                drawRoundRect(
                    brush = LumaHeaderBrush,
                    size = Size(size.width * (card.gap / scaleMax).coerceIn(0f, 1f), size.height),
                    cornerRadius = CornerRadius(radius, radius),
                )
                val x = size.width * (card.maxSensitivityGap / scaleMax)
                drawLine(
                    color = LumaPalette.Navy,
                    start = Offset(x, -4.dp.toPx()),
                    end = Offset(x, size.height + 4.dp.toPx()),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
                )
            }
            Text(
                stringResource(R.string.panel_gap_line, points(card.maxSensitivityGap)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StatusLine(
                good = card.gap <= card.maxSensitivityGap,
                text = stringResource(if (card.gap <= card.maxSensitivityGap) R.string.panel_gap_within else R.string.panel_gap_over),
            )
            if (card.gapUpperBoundExceedsMax) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        stringResource(
                            R.string.panel_gap_warning,
                            skinToneShortName(card.groups.minBy { it.malignant }.group),
                            points(card.gapCiHigh),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun TechnicalDetails(card: EquityCard) {
    val cardTexts = rememberCardTexts()
    var expanded by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { expanded = !expanded }) {
        Text(
            stringResource(if (expanded) R.string.panel_hide_details else R.string.panel_show_details),
            color = LumaPalette.Navy,
            fontWeight = FontWeight.SemiBold,
        )
    }
    if (!expanded) return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        card.groups.forEach { group ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.panel_fitzpatrick, group.group), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(
                        R.string.panel_sensitivity_line,
                        percent(group.sensitivity),
                        percent(group.ciLow),
                        percent(group.ciHigh),
                        number(group.detected),
                        number(group.malignant),
                        number(group.falseNegatives),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    stringResource(
                        R.string.panel_specificity_line,
                        percent(group.specificity),
                        percent(group.inconclusiveRate),
                        number(group.images),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HorizontalDivider()
        }
        Text(
            stringResource(
                R.string.panel_gap_ci,
                points(card.gap),
                points(card.gapCiLow),
                points(card.gapCiHigh),
                cardTexts.translate(card.gateReason),
            ),
            style = MaterialTheme.typography.bodySmall,
        )
        Text(
            listOfNotNull(
                stringResource(R.string.panel_model_line, cardTexts.translate(card.model), card.date),
                card.evaluation?.let(cardTexts::translate),
                stringResource(R.string.panel_validation_note),
            ).joinToString(" "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SkinSwatch(group: String) {
    val fitzpatrick = fitzpatrickGroup(group)
    Box(
        modifier = Modifier
            .size(40.dp)
            .background(
                fitzpatrick?.let(::fitzpatrickSwatchColor) ?: MaterialTheme.colorScheme.surfaceVariant,
                CircleShape,
            )
            .border(1.dp, SwatchOutline, CircleShape),
    )
}

@Composable
private fun StatusLine(good: Boolean, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = if (good) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
            contentDescription = null,
            tint = if (good) StatusGood else StatusCritical,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (good) StatusGood else StatusCritical,
        )
    }
}

internal fun fitzpatrickGroup(group: String): FitzpatrickGroup? = when (group) {
    "I-II" -> FitzpatrickGroup.I_II
    "III-IV" -> FitzpatrickGroup.III_IV
    "V-VI" -> FitzpatrickGroup.V_VI
    else -> null
}

/** Nombre del tono de piel de un grupo Fitzpatrick ("Piel clara"); null si el grupo no se conoce. */
@StringRes
internal fun skinToneRes(group: String): Int? = when (group) {
    "I-II" -> R.string.skin_light
    "III-IV" -> R.string.skin_medium
    "V-VI" -> R.string.skin_dark
    else -> null
}

/** Forma corta para frases y etiquetas pequeñas ("clara"). */
@StringRes
internal fun skinToneShortRes(group: String): Int? = when (group) {
    "I-II" -> R.string.skin_light_short
    "III-IV" -> R.string.skin_medium_short
    "V-VI" -> R.string.skin_dark_short
    else -> null
}

@Composable
internal fun skinToneName(group: String): String =
    skinToneRes(group)?.let { stringResource(it) } ?: stringResource(R.string.skin_group, group)

@Composable
internal fun skinToneShortName(group: String): String =
    skinToneShortRes(group)?.let { stringResource(it) } ?: group

/** Proporción expresada como "N de cada 100", redondeada. */
internal fun perHundred(value: Float): Int = (value * 100).roundToInt()

private fun percent(value: Float): String =
    NumberFormat.getPercentInstance(Locale.getDefault()).apply {
        minimumFractionDigits = 1
        maximumFractionDigits = 1
    }.format(value.toDouble())

private fun points(value: Float): String =
    NumberFormat.getNumberInstance(Locale.getDefault()).apply {
        minimumFractionDigits = 1
        maximumFractionDigits = 1
    }.format(value * 100.0)

private fun number(value: Int): String = NumberFormat.getIntegerInstance(Locale.getDefault()).format(value)
