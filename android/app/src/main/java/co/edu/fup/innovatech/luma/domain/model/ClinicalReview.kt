package co.edu.fup.innovatech.luma.domain.model

/** Resultado de comparar el dictamen del Especialista frente a la salida inicial de la app. */
enum class ReviewOutcome(val displayLabel: String) {
    CONFIRMED("Confirmó la predicción"),
    CORRECTED("Corregido"),
}

/**
 * Acción sugerida al Promotor tras la revisión. No es diagnóstico ni remisión: el Promotor
 * orienta a la persona a consulta y el médico general decide (y remite por la EPS si aplica).
 */
enum class SuggestedAction(val displayLabel: String) {
    PRIORITY_MEDICAL_EVALUATION("Valoración médica prioritaria"),
    NON_URGENT_MEDICAL_EVALUATION("Valoración médica no urgente"),
    NO_CONSULTATION_NEEDED("Sin hallazgos que requieran consulta"),
}

/** Criterio de ordenamiento para la bandeja de revisión clínica (F2.1). */
enum class ReviewQueueSort {
    PRIORITY,
    RECEIVED_DATE,
}

/** Filtros aplicables en la bandeja de revisión clínica (F2.1). */
data class ReviewQueueFilter(
    val healthFacility: String? = null,
    val predictedClass: LesionClass? = null,
    val fitzpatrickGroup: FitzpatrickGroup? = null,
    // La cola se muestra del caso más reciente al más antiguo; los sospechosos de malignidad
    // siguen resaltados en su tarjeta.
    val sortBy: ReviewQueueSort = ReviewQueueSort.RECEIVED_DATE,
    /** Municipio de la sede (catálogo REPS); null = todos. */
    val municipality: String? = null,
    /** Rango de fecha de recepción, en días locales e incluidos ambos extremos; null = sin límite. */
    val receivedFrom: java.time.LocalDate? = null,
    val receivedTo: java.time.LocalDate? = null,
)

/**
 * Proyección anónima de solo lectura de un caso sincronizado para el Especialista (F2.1 y F2.2).
 * Nunca expone `consent_evidence` (firma/testigo) ni datos personales del paciente.
 */
data class ReviewableCaseSummary(
    val caseId: String,
    val healthFacility: String,
    val healthFacilityCode: String? = null,
    val bodyZone: BodyZone,
    val evolution: Evolution,
    val evolutionAmount: Int? = null,
    val evolutionUnit: EvolutionUnit? = null,
    val approxAge: Int,
    val approxAgeUnit: EvolutionUnit = EvolutionUnit.YEARS,
    val sex: Sex,
    val consentResearch: Boolean,
    val imageAvailable: Boolean,
    val imageRemoteUrl: String? = null,
    val modelVersion: String,
    val predictedClass: LesionClass?,
    val classScores: ClassScores,
    val preliminaryFitzpatrick: FitzpatrickGroup? = null,
    val status: CaseStatus,
    val capturedAt: String,
    val receivedAt: String,
) {
    val isInconclusive: Boolean
        get() = predictedClass == null

    init {
        require(isCanonicalUuid(caseId)) { "El id del caso debe ser un UUID en minúsculas" }
        require(healthFacility.isNotBlank()) { "La sede de salud es obligatoria" }
        require(isValidApproximateAge(approxAge, approxAgeUnit)) {
            "La edad aproximada está fuera del rango permitido"
        }
        require(modelVersion.isNotBlank()) { "La versión del modelo es obligatoria" }
    }
}

/**
 * Borrador local del formulario de revisión clínica (F2.2).
 * - Exige elegir grupo Fitzpatrick y acción sugerida antes de habilitar "Guardar revisión".
 * - Impide marcar [candidateForTraining] si el paciente no dio [consentResearch].
 */
data class ReviewDraft(
    val caseId: String,
    val selectedLabel: LesionClass,
    val fitzpatrickGroup: FitzpatrickGroup? = null,
    val suggestedAction: SuggestedAction? = null,
    val comment: String = "",
    val candidateForTraining: Boolean = false,
    val consentResearch: Boolean = false,
) {
    val canMarkAsTrainingCandidate: Boolean
        get() = consentResearch

    val canSubmit: Boolean
        get() =
            isCanonicalUuid(caseId) &&
                fitzpatrickGroup != null &&
                suggestedAction != null &&
                comment.length <= MAX_COMMENT_LENGTH &&
                (!candidateForTraining || consentResearch)

    companion object {
        const val MAX_COMMENT_LENGTH: Int = 1000
    }
}

/**
 * Registro inmutable de una revisión clínica emitida por un Especialista (F2.3 y F2.4).
 * [candidateForTraining] alimenta una cola controlada y nunca dispara reentrenamiento automático.
 */
data class ClinicalReview(
    val reviewId: String,
    val caseId: String,
    val reviewerUserId: String,
    val healthFacility: String,
    val predictedClass: LesionClass?,
    val finalLabel: LesionClass,
    val fitzpatrickGroup: FitzpatrickGroup,
    val outcome: ReviewOutcome,
    val comment: String?,
    val candidateForTraining: Boolean,
    val reviewedAt: String,
    /** Null solo en revisiones guardadas antes de existir este campo. */
    val suggestedAction: SuggestedAction? = null,
    /** Código REPS de la sede; null si el caso no lo trae o el API es anterior a este campo. */
    val healthFacilityCode: String? = null,
) {
    val wasInconclusive: Boolean
        get() = predictedClass == null
}

/** Calcula si la revisión confirmó o corrigió la clasificación orientativa original del modelo. */
fun computeReviewOutcome(
    predictedClass: LesionClass?,
    finalLabel: LesionClass,
): ReviewOutcome =
    if (predictedClass != null && predictedClass == finalLabel) {
        ReviewOutcome.CONFIRMED
    } else {
        ReviewOutcome.CORRECTED
    }