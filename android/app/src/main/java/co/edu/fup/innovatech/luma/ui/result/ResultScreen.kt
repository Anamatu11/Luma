package co.edu.fup.innovatech.luma.ui.result

import androidx.annotation.StringRes
import co.edu.fup.innovatech.luma.R
import androidx.compose.ui.res.stringResource
import co.edu.fup.innovatech.luma.ui.components.LumaHeaderTitle
import co.edu.fup.innovatech.luma.ui.components.bleedHorizontal
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.edu.fup.innovatech.luma.domain.model.ClassScores
import co.edu.fup.innovatech.luma.domain.model.LesionClass
import kotlinx.coroutines.launch
import java.io.IOException

private val AlertContainer = Color(0xFFFBE3E1)
private val AlertContent = Color(0xFF8C1D18)
private val CalmContainer = Color(0xFFE1F1E6)
private val CalmContent = Color(0xFF1D5B33)
private val NeutralContainer = Color(0xFFFFF1D6)
private val NeutralContent = Color(0xFF6B4A00)

/** F1.6: resultado del análisis local (variantes A, B y C). */
@Composable
fun ResultScreen(intakeId: String, ownerUserId: String, onRetake: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val analyzer = remember(context) { CaseAnalyzer(context) }
    var state by remember(intakeId) { mutableStateOf<AnalysisState>(AnalysisState.Analyzing) }
    var retakeError by remember(intakeId) { mutableStateOf<String?>(null) }
    val discardError = stringResource(R.string.result_discard_error)
    val storageError = stringResource(R.string.capture_storage_error)
    LaunchedEffect(intakeId) { state = analyzer.analyze(intakeId, ownerUserId) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        LumaHeaderTitle(
            title = stringResource(R.string.result_title),
            modifier = Modifier.bleedHorizontal(24.dp),
            extendBelow = 0.dp,
        )
        when (val current = state) {
            AnalysisState.Analyzing -> {
                Text(stringResource(R.string.result_analyzing), style = MaterialTheme.typography.headlineSmall)
                CircularProgressIndicator()
                Text(stringResource(R.string.result_offline_note))
            }
            is AnalysisState.Failed -> {
                Text(stringResource(R.string.result_failed_title), style = MaterialTheme.typography.headlineSmall)
                Text(
                    current.rawMessage
                        ?: current.formatArg?.let { stringResource(current.message, it) }
                        ?: stringResource(current.message),
                    color = MaterialTheme.colorScheme.error,
                )
                Text(stringResource(R.string.result_photo_kept))
            }
            is AnalysisState.Completed -> CompletedResult(current)
            AnalysisState.NotSkin -> {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = NeutralContainer,
                        contentColor = NeutralContent,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            stringResource(R.string.result_not_skin_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            stringResource(R.string.result_not_skin_body),
                        )
                    }
                }
                retakeError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(
                    onClick = {
                        scope.launch {
                            try {
                                analyzer.discardPhoto(intakeId)
                                onRetake()
                            } catch (error: IOException) {
                                retakeError = discardError
                            } catch (error: SecurityException) {
                                retakeError = storageError
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.result_retake))
                }
            }
        }
        Text(
            stringResource(R.string.help_disclaimer),
            style = MaterialTheme.typography.bodySmall,
        )
        Button(
            onClick = onBack,
            enabled = state !is AnalysisState.Analyzing,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.result_back_home))
        }
    }
}

@Composable
private fun CompletedResult(result: AnalysisState.Completed) {
    val (container, content) = when (result.variant) {
        ResultVariant.A_MALIGNANT_ALERT -> AlertContainer to AlertContent
        ResultVariant.B_NO_ALERT -> CalmContainer to CalmContent
        ResultVariant.C_INCONCLUSIVE -> NeutralContainer to NeutralContent
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = container, contentColor = content),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(variantLabel(result.variant)), style = MaterialTheme.typography.labelLarge)
            Text(
                stringResource(variantTitle(result.variant)),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(stringResource(variantGuidance(result.variant)))
        }
    }

    Text(stringResource(R.string.result_scores), style = MaterialTheme.typography.titleMedium)
    ScoreBars(result.case.classification.scores)

    Text(
        stringResource(R.string.result_saved_note),
        style = MaterialTheme.typography.bodyMedium,
    )
    Text(
        stringResource(R.string.result_model_info, result.case.modelVersion, result.analysisMillis),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ScoreBars(scores: ClassScores) {
    LesionClass.entries.forEach { lesion ->
        val score = scores[lesion]
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(stringResource(lesionLabel(lesion)))
                Text(stringResource(R.string.result_score_percent, score * 100))
            }
            LinearProgressIndicator(
                progress = { score },
                modifier = Modifier.fillMaxWidth().height(8.dp),
            )
        }
    }
}

@StringRes
private fun variantLabel(variant: ResultVariant) = when (variant) {
    ResultVariant.A_MALIGNANT_ALERT -> R.string.result_variant_a
    ResultVariant.B_NO_ALERT -> R.string.result_variant_b
    ResultVariant.C_INCONCLUSIVE -> R.string.result_variant_c
}

@StringRes
private fun variantTitle(variant: ResultVariant) = when (variant) {
    ResultVariant.A_MALIGNANT_ALERT -> R.string.result_title_a
    ResultVariant.B_NO_ALERT -> R.string.result_title_b
    ResultVariant.C_INCONCLUSIVE -> R.string.result_title_c
}

@StringRes
private fun variantGuidance(variant: ResultVariant) = when (variant) {
    ResultVariant.A_MALIGNANT_ALERT -> R.string.result_guidance_a
    ResultVariant.B_NO_ALERT -> R.string.result_guidance_b
    ResultVariant.C_INCONCLUSIVE -> R.string.result_guidance_c
}

@StringRes
private fun lesionLabel(lesion: LesionClass) = when (lesion) {
    LesionClass.MALIGNANT -> R.string.lesion_malignant
    LesionClass.BENIGN -> R.string.predicted_benign
    LesionClass.NON_NEOPLASTIC -> R.string.predicted_non_neoplastic
}
