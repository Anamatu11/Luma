package co.edu.fup.innovatech.luma.data.remote.review

import co.edu.fup.innovatech.luma.ui.i18n.UiText
import co.edu.fup.innovatech.luma.domain.model.ClinicalReview
import co.edu.fup.innovatech.luma.domain.model.ReviewDraft
import co.edu.fup.innovatech.luma.domain.model.ReviewQueueFilter
import co.edu.fup.innovatech.luma.domain.model.ReviewableCaseSummary

/** Estado explícito de operaciones remotas del módulo Especialista, sin simular datos ni sesiones. */
sealed interface ReviewServiceResult<out T> {
    data class Success<T>(val data: T) : ReviewServiceResult<T>
    data object ServiceNotConnected : ReviewServiceResult<Nothing>
    data object Unauthorized : ReviewServiceResult<Nothing>
    data object Forbidden : ReviewServiceResult<Nothing>
    data class Failure(val message: UiText) : ReviewServiceResult<Nothing>
}

/**
 * Contrato de acceso a datos para el rol Especialista (`CLINICAL_REVIEWER`).
 * La autorización real por rol se valida siempre en FastAPI en cada solicitud.
 */
interface ClinicalReviewRepository {
    suspend fun fetchPendingQueue(
        filter: ReviewQueueFilter = ReviewQueueFilter(),
    ): ReviewServiceResult<List<ReviewableCaseSummary>>

    suspend fun fetchCaseDetail(caseId: String): ReviewServiceResult<ReviewableCaseSummary>

    /** Descarga en memoria RAM (sin caché en disco) la fotografía clínica autenticada para F2.2. */
    suspend fun fetchCaseImage(caseId: String): ReviewServiceResult<ByteArray>

    suspend fun submitReview(draft: ReviewDraft): ReviewServiceResult<ClinicalReview>

    suspend fun fetchReviewedHistory(): ReviewServiceResult<List<ClinicalReview>>
}

/**
 * Implementación por defecto mientras el servicio remoto de revisiones no está conectado.
 * Nunca devuelve casos ficticios en código operativo.
 */
object UnconfiguredClinicalReviewRepository : ClinicalReviewRepository {
    override suspend fun fetchPendingQueue(
        filter: ReviewQueueFilter,
    ): ReviewServiceResult<List<ReviewableCaseSummary>> = ReviewServiceResult.ServiceNotConnected

    override suspend fun fetchCaseDetail(
        caseId: String,
    ): ReviewServiceResult<ReviewableCaseSummary> = ReviewServiceResult.ServiceNotConnected

    override suspend fun fetchCaseImage(
        caseId: String,
    ): ReviewServiceResult<ByteArray> = ReviewServiceResult.ServiceNotConnected

    override suspend fun submitReview(
        draft: ReviewDraft,
    ): ReviewServiceResult<ClinicalReview> = ReviewServiceResult.ServiceNotConnected

    override suspend fun fetchReviewedHistory(): ReviewServiceResult<List<ClinicalReview>> =
        ReviewServiceResult.ServiceNotConnected
}
