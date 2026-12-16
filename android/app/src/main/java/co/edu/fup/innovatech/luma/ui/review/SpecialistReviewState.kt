package co.edu.fup.innovatech.luma.ui.review

import co.edu.fup.innovatech.luma.domain.model.BodyZone
import co.edu.fup.innovatech.luma.domain.model.CaseStatus
import co.edu.fup.innovatech.luma.domain.model.ClinicalReview
import co.edu.fup.innovatech.luma.domain.model.Evolution
import co.edu.fup.innovatech.luma.domain.model.EvolutionUnit
import co.edu.fup.innovatech.luma.domain.model.LesionClass
import co.edu.fup.innovatech.luma.domain.model.ReviewDraft
import co.edu.fup.innovatech.luma.domain.model.ReviewOutcome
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

/** Estado visual explícito del historial de revisiones completadas (F2.4). */
sealed interface ReviewedHistoryUiState {
    data object Loading : ReviewedHistoryUiState
    data object ServiceNotConnected : ReviewedHistoryUiState
    data object SignInRequired : ReviewedHistoryUiState
    data object ForbiddenRole : ReviewedHistoryUiState
    data class Error(val message: String) : ReviewedHistoryUiState
    data class Ready(val reviews: List<ClinicalReview>) : ReviewedHistoryUiState
}

/** Resumen cuantitativo de concordancia y correcciones mostradas en el encabezado de F2.4. */
data class ReviewedHistoryStats(
    val totalCount: Int,
    val correctedCount: Int,
    val confirmedCount: Int,
)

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
 * Selecciona el siguiente caso pendiente tras guardar una revisión en F2.3:
 * prioriza primero dentro del filtro activo y, si ya no quedan en ese filtro, toma el más prioritario global.
 */
fun pickNextCaseForReview(
    remainingCases: List<ReviewableCaseSummary>,
    activeFilter: ReviewQueueFilter,
): ReviewableCaseSummary? =
    filterAndSortReviewQueue(remainingCases, activeFilter).firstOrNull()
        ?: filterAndSortReviewQueue(
            remainingCases,
            ReviewQueueFilter(sortBy = activeFilter.sortBy),
        ).firstOrNull()

/** Calcula los conteos de total, corregidos y confirmados para F2.4. */
fun summarizeReviewedHistory(reviews: List<ClinicalReview>): ReviewedHistoryStats {
    val corrected = reviews.count { it.outcome == ReviewOutcome.CORRECTED }
    return ReviewedHistoryStats(
        totalCount = reviews.size,
        correctedCount = corrected,
        confirmedCount = reviews.size - corrected,
    )
}

/** Formatea la línea de trazabilidad `App -> Especialista · Fitzpatrick` mostrada en F2.4. */
fun formatReviewComparisonSubtitle(review: ClinicalReview): String =
    if (review.outcome == ReviewOutcome.CONFIRMED) {
        "Confirmó la predicción · Fitzpatrick ${review.fitzpatrickGroup.code}"
    } else {
        val originalLabel = review.predictedClass?.displayLabel() ?: "No concluyente"
        "App: $originalLabel → ${review.finalLabel.displayLabel()} · " +
            "Fitzpatrick ${review.fitzpatrickGroup.code}"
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
/** "2026-12-16T..." → "16/12/2026"; si no tiene ese formato, se muestra tal cual. */
internal fun shortDateLabel(isoDateTime: String): String {
    val date = isoDateTime.take(10)
    val parts = date.split("-")
    return if (parts.size == 3 && parts[0].length == 4) "${parts[2]}/${parts[1]}/${parts[0]}" else date
}
