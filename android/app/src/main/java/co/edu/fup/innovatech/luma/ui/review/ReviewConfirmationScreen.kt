package co.edu.fup.innovatech.luma.ui.review

import co.edu.fup.innovatech.luma.ui.i18n.labelRes
import androidx.compose.ui.res.pluralStringResource
import co.edu.fup.innovatech.luma.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.WindowInsets
import co.edu.fup.innovatech.luma.ui.components.LumaPalette
import co.edu.fup.innovatech.luma.ui.components.LumaTopBar
import co.edu.fup.innovatech.luma.ui.components.lumaHeaderBackdrop
import co.edu.fup.innovatech.luma.ui.components.LumaPrimaryButton
import co.edu.fup.innovatech.luma.ui.components.LumaSecondaryButton
import co.edu.fup.innovatech.luma.ui.components.LumaCardShape
import co.edu.fup.innovatech.luma.ui.components.lumaCard
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.edu.fup.innovatech.luma.domain.model.ClinicalReview
import co.edu.fup.innovatech.luma.domain.model.ReviewOutcome
import java.util.Locale

@Composable
fun ReviewConfirmationScreen(
    review: ClinicalReview,
    remainingQueueCount: Int,
    hasNextCase: Boolean,
    onOpenNextCase: () -> Unit,
    onBackToQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isConfirmed = review.outcome == ReviewOutcome.CONFIRMED
    val queueSummaryText = when (remainingQueueCount) {
        0 -> stringResource(R.string.confirmation_none_left)
        else -> pluralStringResource(R.plurals.confirmation_remaining, remainingQueueCount, remainingQueueCount)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LumaPalette.ScreenBackground,
        // Los márgenes del sistema ya los aplica LumaNavHost; aquí sumarían un espacio extra.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            LumaTopBar(modifier = Modifier.lumaHeaderBackdrop())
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
                    LumaPrimaryButton(
                        text = stringResource(R.string.confirmation_next),
                        onClick = onOpenNextCase,
                        enabled = hasNextCase,
                        height = 50.dp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LumaSecondaryButton(
                        text = stringResource(R.string.review_back_to_queue),
                        onClick = onBackToQueue,
                        height = 50.dp,
                        modifier = Modifier.fillMaxWidth(),
                    )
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                color = OliveValidatedBg,
                shape = LumaCardShape,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = OliveValidatedText,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.confirmation_saved),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = OliveValidatedText,
                        )
                        Text(
                            text = stringResource(R.string.confirmation_audited),
                            style = MaterialTheme.typography.bodySmall,
                            color = OliveValidatedText,
                        )
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = LumaCardShape,
                modifier = Modifier.fillMaxWidth().lumaCard(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(
                            R.string.review_case_header,
                            review.caseId.take(4).uppercase(Locale.ROOT),
                            review.healthFacility,
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    SummaryItemRow(
                        label = stringResource(R.string.confirmation_final_label),
                        value = review.finalLabel.displayLabel(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.confirmation_vs_app),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Surface(
                            color = if (isConfirmed) OliveValidatedBg else AmberHighPriorityBg,
                            shape = RoundedCornerShape(4.dp),
                        ) {
                            Text(
                                text = stringResource(review.outcome.labelRes()),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isConfirmed) OliveValidatedText else AmberHighPriorityText,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }

                    if (!isConfirmed) {
                        SummaryItemRow(
                            label = stringResource(R.string.confirmation_change),
                            value = stringResource(
                                R.string.review_change,
                                review.predictedClass.predictionLabel(),
                                review.finalLabel.displayLabel(),
                            ),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.confirmation_fitzpatrick),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(fitzpatrickSwatchColor(review.fitzpatrickGroup)),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = review.fitzpatrickGroup.code,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    review.suggestedAction?.let { action ->
                        SummaryItemRow(
                            label = stringResource(R.string.confirmation_action),
                            value = stringResource(action.labelRes()),
                        )
                    }

                    SummaryItemRow(
                        label = stringResource(R.string.confirmation_training_queue),
                        value = stringResource(
                            if (review.candidateForTraining) R.string.confirmation_training_yes else R.string.confirmation_training_no,
                        ),
                    )

                    if (!review.comment.isNullOrBlank()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        Text(
                            text = stringResource(R.string.confirmation_comment),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = review.comment,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = LumaCardShape,
                modifier = Modifier.fillMaxWidth().lumaCard(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = queueSummaryText,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryItemRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
        )
    }
}