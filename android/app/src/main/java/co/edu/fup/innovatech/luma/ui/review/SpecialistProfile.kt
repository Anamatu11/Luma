package co.edu.fup.innovatech.luma.ui.review

import co.edu.fup.innovatech.luma.ui.i18n.rememberCardTexts
import co.edu.fup.innovatech.luma.ui.i18n.rememberTextResolver
import co.edu.fup.innovatech.luma.ui.i18n.TextResolver
import co.edu.fup.innovatech.luma.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.outlined.PriorityHigh
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import co.edu.fup.innovatech.luma.BuildConfig
import co.edu.fup.innovatech.luma.domain.model.ClinicalReview
import co.edu.fup.innovatech.luma.domain.model.LesionClass
import co.edu.fup.innovatech.luma.domain.model.ReviewOutcome
import co.edu.fup.innovatech.luma.domain.model.UserSession
import co.edu.fup.innovatech.luma.ui.admin.InstalledModel
import co.edu.fup.innovatech.luma.ui.admin.parseInstalledModel
import co.edu.fup.innovatech.luma.ui.components.LumaPrimaryButton
import co.edu.fup.innovatech.luma.ui.components.ProfileAccountHeader
import co.edu.fup.innovatech.luma.ui.components.ProfileInfoRow
import co.edu.fup.innovatech.luma.ui.components.ProfileNoteRow
import co.edu.fup.innovatech.luma.ui.components.ProfileRowDivider
import co.edu.fup.innovatech.luma.ui.components.ProfileSectionCard
import co.edu.fup.innovatech.luma.ui.components.lumaHeaderBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Cifras del perfil del Revisor clínico; null significa "sin dato" (se muestra "—"). */
data class SpecialistProfileStats(
    val pendingCount: Int?,
    val priorityCount: Int?,
    val reviewedCount: Int?,
    val confirmedCount: Int?,
    val trainingCandidates: Int?,
    val lastReviewedAt: String?,
)

/**
 * Calcula las cifras del perfil. La cola cuenta todos los casos pendientes; el historial del
 * servidor trae las revisiones recientes de todo el equipo, así que solo se cuentan las del
 * revisor de la sesión.
 */
fun summarizeSpecialistProfile(
    reviewerUserId: String,
    queueState: ReviewQueueUiState,
    historyState: ReviewedHistoryUiState,
): SpecialistProfileStats {
    val queue = (queueState as? ReviewQueueUiState.Ready)?.allCases
    val mine: List<ClinicalReview>? = (historyState as? ReviewedHistoryUiState.Ready)?.reviews
        ?.filter { it.reviewerUserId.equals(reviewerUserId, ignoreCase = true) }
    return SpecialistProfileStats(
        pendingCount = queue?.size,
        priorityCount = queue?.count { it.predictedClass == LesionClass.MALIGNANT },
        reviewedCount = mine?.size,
        confirmedCount = mine?.count { it.outcome == ReviewOutcome.CONFIRMED },
        trainingCandidates = mine?.count { it.candidateForTraining },
        lastReviewedAt = mine?.maxOfOrNull { it.reviewedAt },
    )
}

/** "12 de 15 (80 %)": revisiones que confirmaron la clasificación de la app. */
internal fun agreementLabel(confirmed: Int?, total: Int?, text: TextResolver): String = when {
    confirmed == null || total == null -> "—"
    total == 0 -> text(R.string.specialist_no_reviews, emptyArray())
    else -> text(R.string.specialist_agreement, arrayOf(confirmed, total, confirmed * 100 / total))
}

/** Perfil del Revisor clínico: cuenta, actividad de revisión, modelo en uso y privacidad. */
@Composable
fun SpecialistProfile(
    session: UserSession,
    queueState: ReviewQueueUiState,
    historyState: ReviewedHistoryUiState,
    isOidcAuthenticated: Boolean,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val classifierName = stringResource(R.string.profile_model_classifier)
    val cardTexts = rememberCardTexts()
    val text = rememberTextResolver()
    var model by remember { mutableStateOf<InstalledModel?>(null) }
    LaunchedEffect(Unit) {
        model = runCatching {
            withContext(Dispatchers.IO) {
                context.assets.open("model_card.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            }.let { parseInstalledModel(classifierName, it) }
        }.getOrNull()
    }
    val stats = summarizeSpecialistProfile(session.userId, queueState, historyState)

    // Con desplazamiento, para que el texto conserve su tamaño en vez de encogerse.
    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        // El encabezado azul continúa detrás de la tarjeta de la cuenta.
        Spacer(Modifier.fillMaxWidth().height(4.dp).lumaHeaderBackdrop(extendBelow = 56.dp))
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ProfileAccountHeader(session, isOidcAuthenticated)

            // "Cerrar sesión" va en la barra superior (chip "Salir"), visible en todas las pestañas.
            if (!isOidcAuthenticated) {
                LumaPrimaryButton(
                    text = stringResource(R.string.specialist_sign_in),
                    onClick = onSignIn,
                    leadingIcon = Icons.AutoMirrored.Outlined.Login,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            ProfileSectionCard(stringResource(R.string.specialist_queue_section)) {
                ProfileInfoRow(Icons.Outlined.Inbox, stringResource(R.string.specialist_pending), stats.pendingCount.orDash())
                ProfileRowDivider()
                ProfileInfoRow(
                    Icons.Outlined.PriorityHigh,
                    stringResource(R.string.specialist_suspected_malignant),
                    stats.priorityCount.orDash(),
                )
            }

            ProfileSectionCard(stringResource(R.string.specialist_activity)) {
                ProfileInfoRow(Icons.Outlined.TaskAlt, stringResource(R.string.specialist_reviewed), stats.reviewedCount.orDash())
                ProfileRowDivider()
                ProfileInfoRow(
                    Icons.Outlined.FactCheck,
                    stringResource(R.string.specialist_agreement_label),
                    agreementLabel(stats.confirmedCount, stats.reviewedCount, text),
                )
                ProfileRowDivider()
                ProfileInfoRow(
                    Icons.Outlined.School,
                    stringResource(R.string.specialist_training_candidates),
                    stats.trainingCandidates.orDash(),
                )
                ProfileRowDivider()
                ProfileInfoRow(
                    Icons.Outlined.Event,
                    stringResource(R.string.specialist_last_review),
                    stats.lastReviewedAt?.let(::shortDateLabel) ?: "—",
                )
            }

            ProfileSectionCard(stringResource(R.string.profile_app)) {
                ProfileInfoRow(
                    icon = Icons.Outlined.Psychology,
                    label = stringResource(R.string.profile_model_in_use),
                    value = model?.name?.let(cardTexts::translate) ?: "—",
                    detail = model?.let {
                        stringResource(if (it.approved) R.string.profile_model_approved else R.string.profile_model_not_approved)
                    },
                )
                ProfileRowDivider()
                ProfileInfoRow(Icons.Outlined.Info, stringResource(R.string.profile_app_version), BuildConfig.VERSION_NAME)
            }

            ProfileSectionCard(stringResource(R.string.profile_security)) {
                ProfileNoteRow(Icons.Outlined.Timer, stringResource(R.string.profile_security_timeout))
                ProfileNoteRow(
                    Icons.Outlined.PersonOff,
                    stringResource(R.string.specialist_no_name),
                )
                ProfileNoteRow(Icons.Outlined.Lock, stringResource(R.string.specialist_audited))
            }
            Spacer(Modifier.height(8.dp))

        }
    }
}

private fun Int?.orDash(): String = this?.toString() ?: "—"
