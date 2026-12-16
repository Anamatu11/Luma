package co.edu.fup.innovatech.luma.ui.review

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
internal fun agreementLabel(confirmed: Int?, total: Int?): String = when {
    confirmed == null || total == null -> "—"
    total == 0 -> "Sin revisiones"
    else -> "$confirmed de $total (${confirmed * 100 / total} %)"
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
    var model by remember { mutableStateOf<InstalledModel?>(null) }
    LaunchedEffect(Unit) {
        model = runCatching {
            withContext(Dispatchers.IO) {
                context.assets.open("model_card.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            }.let { parseInstalledModel("Clasificador", it) }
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
                    text = "Iniciar sesión",
                    onClick = onSignIn,
                    leadingIcon = Icons.AutoMirrored.Outlined.Login,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            ProfileSectionCard("Cola de revisión") {
                ProfileInfoRow(Icons.Outlined.Inbox, "Casos pendientes", stats.pendingCount.orDash())
                ProfileRowDivider()
                ProfileInfoRow(
                    Icons.Outlined.PriorityHigh,
                    "Con sospecha de malignidad",
                    stats.priorityCount.orDash(),
                )
            }

            ProfileSectionCard("Mi actividad reciente") {
                ProfileInfoRow(Icons.Outlined.TaskAlt, "Casos revisados", stats.reviewedCount.orDash())
                ProfileRowDivider()
                ProfileInfoRow(
                    Icons.Outlined.FactCheck,
                    "Coincidencia con la app",
                    agreementLabel(stats.confirmedCount, stats.reviewedCount),
                )
                ProfileRowDivider()
                ProfileInfoRow(
                    Icons.Outlined.School,
                    "Candidatos a entrenamiento",
                    stats.trainingCandidates.orDash(),
                )
                ProfileRowDivider()
                ProfileInfoRow(
                    Icons.Outlined.Event,
                    "Última revisión",
                    stats.lastReviewedAt?.let(::shortDateLabel) ?: "—",
                )
            }

            ProfileSectionCard("Aplicación") {
                ProfileInfoRow(
                    icon = Icons.Outlined.Psychology,
                    label = "Modelo en uso",
                    value = model?.name ?: "—",
                    detail = model?.let { if (it.approved) "Aprobado por la Compuerta de equidad" else "No aprobado" },
                )
                ProfileRowDivider()
                ProfileInfoRow(Icons.Outlined.Info, "Versión de LUMA", BuildConfig.VERSION_NAME)
            }

            ProfileSectionCard("Seguridad y privacidad") {
                ProfileNoteRow(Icons.Outlined.Timer, "La sesión se cierra tras 5 minutos sin uso.")
                ProfileNoteRow(
                    Icons.Outlined.PersonOff,
                    "El nombre del paciente no llega a la revisión: solo la foto y los datos clínicos.",
                )
                ProfileNoteRow(Icons.Outlined.Lock, "Cada revisión queda registrada con tu usuario.")
            }
            Spacer(Modifier.height(8.dp))

        }
    }
}

private fun Int?.orDash(): String = this?.toString() ?: "—"
