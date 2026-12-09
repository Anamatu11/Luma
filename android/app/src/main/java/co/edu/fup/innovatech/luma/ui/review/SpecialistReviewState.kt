package co.edu.fup.innovatech.luma.ui.review

import co.edu.fup.innovatech.luma.domain.model.BodyZone
import co.edu.fup.innovatech.luma.domain.model.CaseStatus
import co.edu.fup.innovatech.luma.domain.model.ClinicalReview
import co.edu.fup.innovatech.luma.domain.model.Evolution
import co.edu.fup.innovatech.luma.domain.model.EvolutionUnit
import co.edu.fup.innovatech.luma.domain.model.LesionClass
import co.edu.fup.innovatech.luma.domain.model.ReviewDraft
import co.edu.fup.innovatech.luma.domain.model.ReviewQueueFilter
import co.edu.fup.innovatech.luma.domain.model.ReviewQueueSort
import co.edu.fup.innovatech.luma.domain.model.ReviewableCaseSummary
import co.edu.fup.innovatech.luma.domain.model.Sex

/** Municipios rurales del Cauca priorizados en los filtros rápidos de F2.1. */
val CAUCA_FILTER_FACILITIES: List<String> = listOf(
    "El Tambo",
    "Timbío",
    "Piendamó",
    "Morales",
    "Cajibío",
    "Suárez",
)

/** Estado visual explícito de la bandeja de revisión (F2.1), sin simular datos ni sesiones. */
sealed interface ReviewQueueUiState {
    data object Loading : ReviewQueueUiState
    data object ServiceNotConnected : ReviewQueueUiState
    data object SignInRequired : ReviewQueueUiState
    data object ForbiddenRole : ReviewQueueUiState
    data class Error(val message: String) : ReviewQueueUiState
    data class Ready(val allCases: List<ReviewableCaseSummary>) : ReviewQueueUiState
}

/** Estado del envío del formulario de revisión clínica en F2.2. */
sealed interface ReviewSubmissionUiState {
    data object Idle : ReviewSubmissionUiState
    data object Submitting : ReviewSubmissionUiState
    data class Saved(val review: ClinicalReview) : ReviewSubmissionUiState
    data class Error(val message: String) : ReviewSubmissionUiState
}

object LesionPhotoZoom {
    const val MIN: Float = 1.0f
    const val MAX: Float = 3.0f
    const val STEP: Float = 0.5f

    fun clamp(scale: Float): Float = scale.coerceIn(MIN, MAX)
    fun zoomIn(current: Float): Float = clamp(current + STEP)
    fun zoomOut(current: Float): Float = clamp(current - STEP)
}

/** Filtra y ordena en memoria los casos pendientes según los controles seleccionados en F2.1. */
fun filterAndSortReviewQueue(
    cases: List<ReviewableCaseSummary>,
    filter: ReviewQueueFilter,
): List<ReviewableCaseSummary> {
    val filtered = cases.filter { item ->
        item.status == CaseStatus.SUBMITTED &&
            (filter.healthFacility == null ||
                item.healthFacility.contains(filter.healthFacility, ignoreCase = true)) &&
            (filter.predictedClass == null || item.predictedClass == filter.predictedClass) &&
            (filter.fitzpatrickGroup == null ||
                item.preliminaryFitzpatrick == filter.fitzpatrickGroup)
    }

    return when (filter.sortBy) {
        ReviewQueueSort.PRIORITY ->
            filtered.sortedWith(
                compareByDescending<ReviewableCaseSummary> {
                    it.predictedClass == LesionClass.MALIGNANT
                }
                    .thenByDescending { it.classScores[LesionClass.MALIGNANT] }
                    .thenByDescending { it.receivedAt },
            )
        ReviewQueueSort.RECEIVED_DATE ->
            filtered.sortedByDescending { it.receivedAt }
    }
}

/**
 * Inicializa el formulario F2.2 preseleccionando la clase sugerida por el modelo,
 * pero exigiendo que el Especialista elija explícitamente el grupo Fitzpatrick.
 */
fun createInitialReviewDraft(caseSummary: ReviewableCaseSummary): ReviewDraft =
    ReviewDraft(
        caseId = caseSummary.caseId,
        selectedLabel = caseSummary.predictedClass ?: LesionClass.MALIGNANT,
        fitzpatrickGroup = null,
        comment = "",
        candidateForTraining = false,
        consentResearch = caseSummary.consentResearch,
    )

fun BodyZone.displayLabel(): String = when (this) {
    BodyZone.HEAD_NECK -> "Cabeza y cuello"
    BodyZone.TRUNK -> "Tronco"
    BodyZone.RIGHT_ARM -> "Brazo derecho"
    BodyZone.LEFT_ARM -> "Brazo izquierdo"
    BodyZone.RIGHT_LEG -> "Pierna derecha"
    BodyZone.LEFT_LEG -> "Pierna izquierda"
}

fun Evolution.displayLabel(): String = when (this) {
    Evolution.UNDER_1_MONTH -> "< 1 mes"
    Evolution.FROM_1_TO_6_MONTHS -> "1–6 meses"
    Evolution.OVER_6_MONTHS -> "> 6 meses"
    Evolution.UNKNOWN -> "No sabe"
}

fun Sex.displayLabel(): String = when (this) {
    Sex.FEMALE -> "Mujer"
    Sex.MALE -> "Hombre"
    Sex.UNDISCLOSED -> "Prefiere no decir"
}

fun LesionClass.displayLabel(): String = when (this) {
    LesionClass.MALIGNANT -> "Maligno"
    LesionClass.BENIGN -> "Benigno"
    LesionClass.NON_NEOPLASTIC -> "No neoplásico"
}

fun formatApproximateAge(amount: Int, unit: EvolutionUnit): String {
    val unitLabel = when (unit) {
        EvolutionUnit.DAYS -> if (amount == 1) "día" else "días"
        EvolutionUnit.WEEKS -> if (amount == 1) "semana" else "semanas"
        EvolutionUnit.MONTHS -> if (amount == 1) "mes" else "meses"
        EvolutionUnit.YEARS -> if (amount == 1) "año" else "años"
    }
    return "$amount $unitLabel"
}