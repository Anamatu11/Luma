package co.edu.fup.innovatech.luma.ui.review

import androidx.compose.foundation.layout.WindowInsets
import co.edu.fup.innovatech.luma.ui.components.LumaPalette
import co.edu.fup.innovatech.luma.ui.components.lumaHeaderBackdrop
import co.edu.fup.innovatech.luma.ui.components.LumaPrimaryButton
import co.edu.fup.innovatech.luma.ui.components.LumaSecondaryButton
import co.edu.fup.innovatech.luma.ui.components.LumaCardShape
import co.edu.fup.innovatech.luma.ui.components.lumaCard
import androidx.compose.ui.graphics.Color
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.edu.fup.innovatech.luma.domain.model.FitzpatrickGroup
import co.edu.fup.innovatech.luma.domain.model.SuggestedAction
import co.edu.fup.innovatech.luma.domain.model.LesionClass
import co.edu.fup.innovatech.luma.domain.model.ReviewDraft
import co.edu.fup.innovatech.luma.domain.model.ReviewableCaseSummary
import java.util.Locale

/** Estado de la fotografía clínica en F2.2; los bytes viven solo en memoria, nunca en disco. */
sealed interface CaseImageUiState {
    data object NotRequested : CaseImageUiState
    data object Loading : CaseImageUiState
    class Loaded(val bytes: ByteArray) : CaseImageUiState
    data class Unavailable(val message: String) : CaseImageUiState
}

@Composable
fun CaseReviewDetailScreen(
    caseSummary: ReviewableCaseSummary,
    draft: ReviewDraft,
    submissionState: ReviewSubmissionUiState,
    onDraftChange: (ReviewDraft) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit,
    imageState: CaseImageUiState = CaseImageUiState.NotRequested,
    modifier: Modifier = Modifier,
) {
    val isSubmitting = submissionState is ReviewSubmissionUiState.Submitting

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LumaPalette.ScreenBackground,
        // Los márgenes del sistema ya los aplica LumaNavHost; aquí sumarían un espacio extra.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .lumaHeaderBackdrop(cornerRadius = 28.dp)
                    .padding(start = 8.dp, end = 16.dp, top = 10.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, enabled = !isSubmitting) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Volver a la cola",
                        tint = Color.White,
                    )
                }
                Column {
                    Text(
                        text = "Caso #${caseSummary.caseId.take(4).uppercase(Locale.ROOT)} · " +
                            caseSummary.healthFacility,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Text(
                        text = "Volver a la cola",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f),
                    )
                }
            }
        },
        bottomBar = {
            Surface(
                color = Color.White,
                shadowElevation = 8.dp,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val missing = listOfNotNull(
                        "el grupo Fitzpatrick".takeIf { draft.fitzpatrickGroup == null },
                        "la acción sugerida".takeIf { draft.suggestedAction == null },
                    )
                    if (missing.isNotEmpty()) {
                        Text(
                            text = "Elige ${missing.joinToString(" y ")} para guardar",
                            style = MaterialTheme.typography.labelMedium,
                            color = AmberHighPriorityText,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    if (submissionState is ReviewSubmissionUiState.Error) {
                        Text(
                            text = submissionState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LumaSecondaryButton(
                            text = "Omitir por ahora",
                            onClick = onBack,
                            enabled = !isSubmitting,
                            height = 50.dp,
                            modifier = Modifier.weight(1f),
                        )
                        LumaPrimaryButton(
                            text = if (isSubmitting) "Guardando…" else "Guardar revisión",
                            onClick = onSubmit,
                            enabled = draft.canSubmit && !isSubmitting,
                            height = 50.dp,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ZoomableLesionViewerCard(caseSummary = caseSummary, imageState = imageState)
            CaseMetadataCard(caseSummary = caseSummary)
            ModelScoresCard(caseSummary = caseSummary)
            ClinicalReviewFormCard(
                draft = draft,
                enabled = !isSubmitting,
                onDraftChange = onDraftChange,
            )
        }
    }
}

@Composable
private fun ZoomableLesionViewerCard(
    caseSummary: ReviewableCaseSummary,
    imageState: CaseImageUiState,
) {
    val decodedBitmap = remember(imageState) {
        (imageState as? CaseImageUiState.Loaded)?.bytes?.let { bytes ->
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }
    }
    var zoomScale by remember(caseSummary.caseId) { mutableFloatStateOf(LesionPhotoZoom.MIN) }
    var panOffset by remember(caseSummary.caseId) { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, offsetChange, _ ->
        val updatedScale = LesionPhotoZoom.clamp(zoomScale * zoomChange)
        zoomScale = updatedScale
        panOffset = if (updatedScale > LesionPhotoZoom.MIN) panOffset + offsetChange else Offset.Zero
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = LumaCardShape,
        modifier = Modifier.fillMaxWidth().lumaCard(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clipToBounds()
                    .transformable(state = transformState),
                contentAlignment = Alignment.Center,
            ) {
                val zoomLayer = Modifier.graphicsLayer(
                    scaleX = zoomScale,
                    scaleY = zoomScale,
                    translationX = panOffset.x,
                    translationY = panOffset.y,
                )
                when {
                    decodedBitmap != null -> {
                        Image(
                            bitmap = decodedBitmap,
                            contentDescription = "Fotografía clínica · ${caseSummary.bodyZone.displayLabel()}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().then(zoomLayer),
                        )
                    }
                    imageState is CaseImageUiState.Loading -> {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
                    }
                    else -> {
                        val detail = when {
                            !caseSummary.imageAvailable ->
                                "Sin imagen adjunta o retirada tras política de privacidad"
                            imageState is CaseImageUiState.Unavailable -> imageState.message
                            imageState is CaseImageUiState.Loaded ->
                                "No fue posible decodificar la imagen recibida"
                            else -> "Inicia sesión OIDC para descargar la foto por canal autenticado"
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (caseSummary.imageAvailable) {
                                    "Fotografía clínica · ${caseSummary.bodyZone.displayLabel()}"
                                } else {
                                    "Fotografía no disponible en el servidor"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = detail,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Pellizca para ampliar",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            zoomScale = LesionPhotoZoom.zoomOut(zoomScale)
                            if (zoomScale == LesionPhotoZoom.MIN) panOffset = Offset.Zero
                        },
                        enabled = zoomScale > LesionPhotoZoom.MIN,
                    ) {
                        Text("−")
                    }
                    Text(
                        text = String.format(Locale("es", "CO"), "%.1f×", zoomScale),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    OutlinedButton(
                        onClick = { zoomScale = LesionPhotoZoom.zoomIn(zoomScale) },
                        enabled = zoomScale < LesionPhotoZoom.MAX,
                    ) {
                        Text("+")
                    }
                }
            }
        }
    }
}

@Composable
private fun CaseMetadataCard(caseSummary: ReviewableCaseSummary) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = LumaCardShape,
        modifier = Modifier.fillMaxWidth().lumaCard(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "Datos anónimos del caso",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            MetadataRow("Zona", caseSummary.bodyZone.displayLabel())
            MetadataRow("Evolución", caseSummary.evolution.displayLabel())
            MetadataRow(
                "Edad · sexo",
                "${formatApproximateAge(caseSummary.approxAge, caseSummary.approxAgeUnit)} · " +
                    caseSummary.sex.displayLabel(),
            )
            MetadataRow("Recibido", caseSummary.receivedAt.take(16).replace('T', ' '))
        }
    }
}

@Composable
private fun MetadataRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun ModelScoresCard(caseSummary: ReviewableCaseSummary) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = LumaCardShape,
        modifier = Modifier.fillMaxWidth().lumaCard(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Resultado de la app",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "${caseSummary.modelVersion} · MindSpore Lite",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (caseSummary.isInconclusive) {
                Text(
                    text = "Resultado orientativo no concluyente (baja certeza)",
                    style = MaterialTheme.typography.labelMedium,
                    color = AmberHighPriorityText,
                )
            }
            LesionClass.entries.forEach { lesion ->
                val score = caseSummary.classScores[lesion]
                val barColor = if (lesion == LesionClass.MALIGNANT) {
                    AmberHighPriorityBorder
                } else {
                    MaterialTheme.colorScheme.primary
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = lesion.displayLabel(),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            text = formatProbabilityEs(score),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { score },
                        color = barColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                    )
                }
            }
        }
    }
}

@Composable
private fun ClinicalReviewFormCard(
    draft: ReviewDraft,
    enabled: Boolean,
    onDraftChange: (ReviewDraft) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = LumaCardShape,
        modifier = Modifier.fillMaxWidth().lumaCard(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Tu revisión",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Etiqueta clínica (preseleccionada con la predicción)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LesionClass.entries.forEach { lesion ->
                        FilterChip(
                            selected = draft.selectedLabel == lesion,
                            onClick = { onDraftChange(draft.copy(selectedLabel = lesion)) },
                            enabled = enabled,
                            label = { Text(lesion.displayLabel()) },
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Grupo Fitzpatrick (obligatorio)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FitzpatrickGroup.entries.forEach { group ->
                        FilterChip(
                            selected = draft.fitzpatrickGroup == group,
                            onClick = { onDraftChange(draft.copy(fitzpatrickGroup = group)) },
                            enabled = enabled,
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(fitzpatrickSwatchColor(group)),
                                )
                            },
                            label = { Text(group.code) },
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Acción sugerida para el promotor (obligatorio)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SuggestedAction.entries.forEach { action ->
                    FilterChip(
                        selected = draft.suggestedAction == action,
                        onClick = { onDraftChange(draft.copy(suggestedAction = action)) },
                        enabled = enabled,
                        label = { Text(action.displayLabel) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Text(
                    text = "El promotor la verá para orientar a la persona. No es diagnóstico " +
                        "ni remisión: el médico general decide en la consulta.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            OutlinedTextField(
                value = draft.comment,
                onValueChange = { text ->
                    if (text.length <= ReviewDraft.MAX_COMMENT_LENGTH) {
                        onDraftChange(draft.copy(comment = text))
                    }
                },
                enabled = enabled,
                label = { Text("Comentario clínico (opcional)") },
                placeholder = { Text("Hallazgos, sugerencia de conducta…") },
                supportingText = {
                    Text("${draft.comment.length} / ${ReviewDraft.MAX_COMMENT_LENGTH} · No incluir datos personales")
                },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Candidato para entrenamiento",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = if (draft.canMarkAsTrainingCandidate) {
                            "Tu revisión no reentrena el modelo automáticamente."
                        } else {
                            "No disponible: el paciente no autorizó uso en investigación."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = draft.candidateForTraining,
                    onCheckedChange = { checked ->
                        if (draft.canMarkAsTrainingCandidate) {
                            onDraftChange(draft.copy(candidateForTraining = checked))
                        }
                    },
                    enabled = enabled && draft.canMarkAsTrainingCandidate,
                )
            }
        }
    }
}