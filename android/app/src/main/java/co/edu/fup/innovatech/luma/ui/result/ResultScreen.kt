package co.edu.fup.innovatech.luma.ui.result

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
import java.util.Locale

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
    LaunchedEffect(intakeId) { state = analyzer.analyze(intakeId, ownerUserId) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        LumaHeaderTitle(
            title = "Análisis de la fotografía",
            modifier = Modifier.bleedHorizontal(24.dp),
            extendBelow = 0.dp,
        )
        when (val current = state) {
            AnalysisState.Analyzing -> {
                Text("Analizando la fotografía…", style = MaterialTheme.typography.headlineSmall)
                CircularProgressIndicator()
                Text("El análisis se hace en el teléfono y no necesita internet.")
            }
            is AnalysisState.Failed -> {
                Text("No se generó un resultado", style = MaterialTheme.typography.headlineSmall)
                Text(current.message, color = MaterialTheme.colorScheme.error)
                Text("La fotografía quedó guardada cifrada para este ingreso.")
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
                            "No se reconoce la imagen como piel",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "Toma otra foto enfocando solo la lesión sobre la piel, con buena luz. " +
                                "No fotografíes pantallas, papeles ni objetos.",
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
                                retakeError = "No se pudo descartar la foto anterior."
                            } catch (error: SecurityException) {
                                retakeError = "El almacenamiento cifrado no está disponible."
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Tomar otra foto")
                }
            }
        }
        Text(
            "LUMA apoya el tamizaje; no reemplaza un diagnóstico médico.",
            style = MaterialTheme.typography.bodySmall,
        )
        Button(
            onClick = onBack,
            enabled = state !is AnalysisState.Analyzing,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Volver al inicio")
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
            Text(variantLabel(result.variant), style = MaterialTheme.typography.labelLarge)
            Text(
                variantTitle(result.variant),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(variantGuidance(result.variant))
        }
    }

    Text("Puntajes del modelo", style = MaterialTheme.typography.titleMedium)
    ScoreBars(result.case.classification.scores)

    Text(
        "Caso guardado y cifrado en el teléfono. Se enviará al servidor cuando haya conexión y una sesión activa.",
        style = MaterialTheme.typography.bodyMedium,
    )
    Text(
        "Modelo: ${result.case.modelVersion} · análisis en ${result.analysisMillis} ms",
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
                Text(lesionLabel(lesion))
                Text(String.format(Locale.forLanguageTag("es-CO"), "%.1f %%", score * 100))
            }
            LinearProgressIndicator(
                progress = { score },
                modifier = Modifier.fillMaxWidth().height(8.dp),
            )
        }
    }
}

private fun variantLabel(variant: ResultVariant) = when (variant) {
    ResultVariant.A_MALIGNANT_ALERT -> "Resultado A"
    ResultVariant.B_NO_ALERT -> "Resultado B"
    ResultVariant.C_INCONCLUSIVE -> "Resultado C"
}

private fun variantTitle(variant: ResultVariant) = when (variant) {
    ResultVariant.A_MALIGNANT_ALERT -> "Posible lesión maligna"
    ResultVariant.B_NO_ALERT -> "Sin signos de alerta"
    ResultVariant.C_INCONCLUSIVE -> "Resultado no concluyente"
}

private fun variantGuidance(variant: ResultVariant) = when (variant) {
    ResultVariant.A_MALIGNANT_ALERT ->
        "Remita a valoración médica prioritaria. Un especialista revisará este caso."
    ResultVariant.B_NO_ALERT ->
        "La lesión parece benigna o no neoplásica. Seguimiento habitual; consulte si cambia " +
            "de tamaño, color o forma, sangra o duele."
    ResultVariant.C_INCONCLUSIVE ->
        "El modelo no tiene confianza suficiente. Tome de nuevo la foto en un nuevo ingreso " +
            "o remita a valoración médica."
}

private fun lesionLabel(lesion: LesionClass) = when (lesion) {
    LesionClass.MALIGNANT -> "Maligno"
    LesionClass.BENIGN -> "Benigno"
    LesionClass.NON_NEOPLASTIC -> "No neoplásico"
}
