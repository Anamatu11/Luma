package co.edu.fup.innovatech.luma.ui.review

import co.edu.fup.innovatech.luma.ui.i18n.labelRes
import co.edu.fup.innovatech.luma.ui.promoter.localDateTimeLabel
import co.edu.fup.innovatech.luma.ui.i18n.asString
import co.edu.fup.innovatech.luma.ui.i18n.UiText
import co.edu.fup.innovatech.luma.R
import androidx.compose.ui.res.stringResource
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
    data class Unavailable(val message: UiText) : CaseImageUiState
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
                        contentDescription = stringResource(R.string.review_back_to_queue),
                        tint = Color.White,
                    )
                }
                Column {
                    Text(
                        text = stringResource(
                            R.string.review_case_header,
                            caseSummary.caseId.take(4).uppercase(Locale.ROOT),
                            caseSummary.healthFacility,
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Text(
                        text = stringResource(R.string.review_back_to_queue),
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
                        stringResource(R.string.review_missing_fitzpatrick).takeIf { draft.fitzpatrickGroup == null },
                        stringResource(R.string.review_missing_action).takeIf { draft.suggestedAction == null },
                    )
                    val join = stringResource(R.string.review_missing_join)
                    if (missing.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.review_choose_to_save, missing.joinToString(join)),
                            style = MaterialTheme.typography.labelMedium,
                            color = AmberHighPriorityText,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    if (submissionState is ReviewSubmissionUiState.Error) {
                        Text(
                            text = submissionState.message.asString(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LumaSecondaryButton(
                            text = stringResource(R.string.review_skip),
                            onClick = onBack,
                            enabled = !isSubmitting,
                            height = 50.dp,
                            modifier = Modifier.weight(1f),
                        )
                        LumaPrimaryButton(
                            text = stringResource(if (isSubmitting) R.string.review_saving else R.string.review_save),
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
                            contentDescription = stringResource(R.string.review_photo, caseSummary.bodyZone.displayLabel()),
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
                                stringResource(R.string.review_no_image)
                            imageState is CaseImageUiState.Unavailable -> imageState.message.asString()
                            imageState is CaseImageUiState.Loaded ->
                                stringResource(R.string.review_decode_error)
                            else -> stringResource(R.string.review_sign_in_photo)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (caseSummary.imageAvailable) {
                                    stringResource(R.string.review_photo, caseSummary.bodyZone.displayLabel())
                                } else {
                                    stringResource(R.string.review_photo_unavailable)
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
                    text = stringResource(R.string.review_pinch),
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
                        text = stringResource(R.string.review_zoom, zoomScale),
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
                text = stringResource(R.string.review_anonymous_data),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            MetadataRow(stringResource(R.string.review_zone), caseSummary.bodyZone.displayLabel())
            MetadataRow(stringResource(R.string.review_evolution), caseSummary.evolution.displayLabel())
            MetadataRow(
                stringResource(R.string.review_age_sex),
                "${formatApproximateAge(caseSummary.approxAge, caseSummary.approxAgeUnit)} · " +
                    caseSummary.sex.displayLabel(),
            )
            MetadataRow(stringResource(R.string.review_received), localDateTimeLabel(caseSummary.receivedAt))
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
                    text = stringResource(R.string.review_app_result),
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
                    text = stringResource(R.string.review_inconclusive),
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
                text = stringResource(R.string.review_yours),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.review_clinical_label),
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
                    text = stringResource(R.string.review_fitzpatrick_required),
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
                    text = stringResource(R.string.review_action_required),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SuggestedAction.entries.forEach { action ->
                    FilterChip(
                        selected = draft.suggestedAction == action,
                        onClick = { onDraftChange(draft.copy(suggestedAction = action)) },
                        enabled = enabled,
                        label = { Text(stringResource(action.labelRes())) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Text(
                    text = stringResource(R.string.review_action_note),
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
                label = { Text(stringResource(R.string.review_comment)) },
                placeholder = { Text(stringResource(R.string.review_comment_placeholder)) },
                supportingText = {
                    Text(stringResource(R.string.review_comment_counter, draft.comment.length, ReviewDraft.MAX_COMMENT_LENGTH))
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
                        text = stringResource(R.string.review_training_candidate),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = if (draft.canMarkAsTrainingCandidate) {
                            stringResource(R.string.review_training_note)
                        } else {
                            stringResource(R.string.review_training_unavailable)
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