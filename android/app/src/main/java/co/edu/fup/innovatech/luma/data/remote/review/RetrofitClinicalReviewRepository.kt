package co.edu.fup.innovatech.luma.data.remote.review

import co.edu.fup.innovatech.luma.data.remote.AccessTokenProvider
import co.edu.fup.innovatech.luma.domain.model.BodyZone
import co.edu.fup.innovatech.luma.domain.model.CaseStatus
import co.edu.fup.innovatech.luma.domain.model.ClassScores
import co.edu.fup.innovatech.luma.domain.model.ClinicalReview
import co.edu.fup.innovatech.luma.domain.model.Evolution
import co.edu.fup.innovatech.luma.domain.model.EvolutionUnit
import co.edu.fup.innovatech.luma.domain.model.FitzpatrickGroup
import co.edu.fup.innovatech.luma.domain.model.LesionClass
import co.edu.fup.innovatech.luma.domain.model.ReviewDraft
import co.edu.fup.innovatech.luma.domain.model.ReviewOutcome
import co.edu.fup.innovatech.luma.domain.model.ReviewQueueFilter
import co.edu.fup.innovatech.luma.domain.model.ReviewQueueSort
import co.edu.fup.innovatech.luma.domain.model.ReviewableCaseSummary
import co.edu.fup.innovatech.luma.domain.model.Sex
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

internal interface ClinicalReviewHttpApi {
    @GET("api/v1/reviews/queue")
    suspend fun fetchQueue(
        @Header("Authorization") authorization: String,
        @Query("health_facility") healthFacility: String? = null,
        @Query("predicted_class") predictedClass: String? = null,
        @Query("sort_by") sortBy: String = "priority",
    ): List<ReviewableCaseDto>

    @GET("api/v1/reviews/cases/{caseId}")
    suspend fun fetchCaseDetail(
        @Header("Authorization") authorization: String,
        @Path("caseId") caseId: String,
    ): ReviewableCaseDto

    @POST("api/v1/reviews/cases/{caseId}")
    suspend fun submitReview(
        @Header("Authorization") authorization: String,
        @Path("caseId") caseId: String,
        @Body payload: ReviewCreateRequestDto,
    ): ReviewResponseDto

    @GET("api/v1/reviews/history")
    suspend fun fetchHistory(
        @Header("Authorization") authorization: String,
    ): List<ReviewResponseDto>
}

internal data class ReviewableCaseDto(
    val id: String,
    @SerializedName("health_facility") val healthFacility: String,
    @SerializedName("health_facility_code") val healthFacilityCode: String?,
    @SerializedName("body_zone") val bodyZone: String,
    val evolution: String,
    @SerializedName("evolution_amount") val evolutionAmount: Int?,
    @SerializedName("evolution_unit") val evolutionUnit: String?,
    @SerializedName("approx_age") val approxAge: Int,
    @SerializedName("approx_age_unit") val approxAgeUnit: String?,
    val sex: String,
    @SerializedName("consent_research") val consentResearch: Boolean,
    @SerializedName("predicted_class") val predictedClass: String?,
    @SerializedName("score_malignant") val scoreMalignant: Float,
    @SerializedName("score_benign") val scoreBenign: Float,
    @SerializedName("score_non_neoplastic") val scoreNonNeoplastic: Float,
    @SerializedName("model_version") val modelVersion: String,
    val status: String,
    @SerializedName("captured_at") val capturedAt: String,
    @SerializedName("received_at") val receivedAt: String,
    @SerializedName("image_available") val imageAvailable: Boolean,
) {
    fun toDomain(baseUrl: String): ReviewableCaseSummary {
        val normalizedBase = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        return ReviewableCaseSummary(
            caseId = id,
            healthFacility = healthFacility,
            healthFacilityCode = healthFacilityCode,
            bodyZone = parseEnumOrFail(bodyZone, "body_zone"),
            evolution = parseEnumOrFail(evolution, "evolution"),
            evolutionAmount = evolutionAmount,
            evolutionUnit = evolutionUnit?.let { parseEnumOrFail(it, "evolution_unit") },
            approxAge = approxAge,
            approxAgeUnit = approxAgeUnit?.let { parseEnumOrFail(it, "approx_age_unit") }
                ?: EvolutionUnit.YEARS,
            sex = parseEnumOrFail(sex, "sex"),
            consentResearch = consentResearch,
            imageAvailable = imageAvailable,
            imageRemoteUrl = if (imageAvailable) "${normalizedBase}api/v1/cases/$id/image" else null,
            modelVersion = modelVersion,
            predictedClass = predictedClass?.let { parseEnumOrFail(it, "predicted_class") },
            classScores = ClassScores(
                mapOf(
                    LesionClass.MALIGNANT to scoreMalignant,
                    LesionClass.BENIGN to scoreBenign,
                    LesionClass.NON_NEOPLASTIC to scoreNonNeoplastic,
                ),
            ),
            preliminaryFitzpatrick = null,
            status = parseEnumOrFail(status, "status"),
            capturedAt = capturedAt,
            receivedAt = receivedAt,
        )
    }
}

internal data class ReviewCreateRequestDto(
    @SerializedName("final_label") val finalLabel: String,
    @SerializedName("fitzpatrick_group") val fitzpatrickGroup: String,
    @SerializedName("suggested_action") val suggestedAction: String,
    val comment: String?,
    @SerializedName("candidate_for_training") val candidateForTraining: Boolean,
)

internal data class ReviewResponseDto(
    val id: String,
    @SerializedName("case_id") val caseId: String,
    @SerializedName("reviewer_user_id") val reviewerUserId: String,
    @SerializedName("health_facility") val healthFacility: String,
    @SerializedName("health_facility_code") val healthFacilityCode: String? = null,
    @SerializedName("predicted_class") val predictedClass: String?,
    @SerializedName("final_label") val finalLabel: String,
    @SerializedName("fitzpatrick_group") val fitzpatrickGroup: String,
    val outcome: String,
    @SerializedName("suggested_action") val suggestedAction: String?,
    val comment: String?,
    @SerializedName("candidate_for_training") val candidateForTraining: Boolean,
    @SerializedName("reviewed_at") val reviewedAt: String,
) {
    fun toDomain(): ClinicalReview = ClinicalReview(
        reviewId = id,
        caseId = caseId,
        reviewerUserId = reviewerUserId,
        healthFacility = healthFacility,
        healthFacilityCode = healthFacilityCode,
        predictedClass = predictedClass?.let { parseEnumOrFail(it, "predicted_class") },
        finalLabel = parseEnumOrFail(finalLabel, "final_label"),
        fitzpatrickGroup = parseEnumOrFail(fitzpatrickGroup, "fitzpatrick_group"),
        outcome = parseEnumOrFail(outcome, "outcome"),
        comment = comment,
        candidateForTraining = candidateForTraining,
        reviewedAt = reviewedAt,
        suggestedAction = suggestedAction?.let { parseEnumOrFail(it, "suggested_action") },
    )
}

private inline fun <reified E : Enum<E>> parseEnumOrFail(raw: String, fieldName: String): E =
    enumValues<E>().firstOrNull { it.name == raw }
        ?: throw IOException("Valor inválido recibido desde la API en $fieldName")

class RetrofitClinicalReviewRepository internal constructor(
    private val baseUrl: String,
    private val api: ClinicalReviewHttpApi,
    private val accessTokenProvider: AccessTokenProvider,
    private val isAuthenticatedProvider: () -> Boolean,
) : ClinicalReviewRepository {

    override suspend fun fetchPendingQueue(
        filter: ReviewQueueFilter,
    ): ReviewServiceResult<List<ReviewableCaseSummary>> = executeAuthorizedCall { bearer ->
        val sortParam = when (filter.sortBy) {
            ReviewQueueSort.PRIORITY -> "priority"
            ReviewQueueSort.RECEIVED_DATE -> "received_at"
        }
        api.fetchQueue(
            authorization = bearer,
            healthFacility = filter.healthFacility,
            predictedClass = filter.predictedClass?.name,
            sortBy = sortParam,
        ).map { it.toDomain(baseUrl) }
    }

    override suspend fun fetchCaseDetail(
        caseId: String,
    ): ReviewServiceResult<ReviewableCaseSummary> = executeAuthorizedCall { bearer ->
        api.fetchCaseDetail(authorization = bearer, caseId = caseId).toDomain(baseUrl)
    }

    override suspend fun fetchCaseImage(
        caseId: String,
    ): ReviewServiceResult<ByteArray> {
        if (!isAuthenticatedProvider()) {
            return ReviewServiceResult.Unauthorized
        }
        return try {
            val token = accessTokenProvider.freshAccessToken()
            if (token.isBlank()) {
                return ReviewServiceResult.Unauthorized
            }
            withContext(Dispatchers.IO) {
                val normalizedBase = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
                val connection = (URL("${normalizedBase}api/v1/cases/$caseId/image")
                    .openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15_000
                    readTimeout = 15_000
                    useCaches = false
                    setRequestProperty("Authorization", "Bearer $token")
                }
                try {
                    when (val code = connection.responseCode) {
                        200 -> {
                            val bytes = connection.inputStream.use { it.readBytes() }
                            if (bytes.isEmpty()) {
                                ReviewServiceResult.Failure("La imagen recibida está vacía.")
                            } else {
                                ReviewServiceResult.Success(bytes)
                            }
                        }
                        401 -> ReviewServiceResult.Unauthorized
                        403 -> ReviewServiceResult.Forbidden
                        404 -> ReviewServiceResult.Failure("La fotografía ya no está disponible.")
                        else -> ReviewServiceResult.Failure(
                            "No fue posible descargar la fotografía ($code).",
                        )
                    }
                } finally {
                    connection.disconnect()
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (ioError: IOException) {
            ReviewServiceResult.Failure(
                ioError.message ?: "Error de red al descargar la fotografía.",
            )
        }
    }

    override suspend fun submitReview(
        draft: ReviewDraft,
    ): ReviewServiceResult<ClinicalReview> {
        val fitzpatrick = draft.fitzpatrickGroup
            ?: return ReviewServiceResult.Failure("Elige el grupo Fitzpatrick para guardar.")
        val suggestedAction = draft.suggestedAction
            ?: return ReviewServiceResult.Failure("Elige la acción sugerida para el promotor.")
        if (draft.candidateForTraining && !draft.consentResearch) {
            return ReviewServiceResult.Failure(
                "El caso no cuenta con consentimiento de investigación.",
            )
        }
        val payload = ReviewCreateRequestDto(
            finalLabel = draft.selectedLabel.name,
            fitzpatrickGroup = fitzpatrick.name,
            suggestedAction = suggestedAction.name,
            comment = draft.comment.trim().ifEmpty { null },
            candidateForTraining = draft.candidateForTraining,
        )
        return executeAuthorizedCall { bearer ->
            api.submitReview(
                authorization = bearer,
                caseId = draft.caseId,
                payload = payload,
            ).toDomain()
        }
    }

    override suspend fun fetchReviewedHistory(): ReviewServiceResult<List<ClinicalReview>> =
        executeAuthorizedCall { bearer ->
            api.fetchHistory(authorization = bearer).map { it.toDomain() }
        }

    private suspend fun <T> executeAuthorizedCall(
        block: suspend (bearerHeader: String) -> T,
    ): ReviewServiceResult<T> {
        if (!isAuthenticatedProvider()) {
            return ReviewServiceResult.Unauthorized
        }
        return try {
            val token = accessTokenProvider.freshAccessToken()
            if (token.isBlank()) {
                ReviewServiceResult.Unauthorized
            } else {
                ReviewServiceResult.Success(block("Bearer $token"))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (httpError: HttpException) {
            when (httpError.code()) {
                401 -> ReviewServiceResult.Unauthorized
                403 -> ReviewServiceResult.Forbidden
                404 -> ReviewServiceResult.Failure("El caso solicitado no existe.")
                409 -> ReviewServiceResult.Failure("Este caso ya cuenta con una revisión registrada.")
                422 -> ReviewServiceResult.Failure("Datos de revisión no válidos o sin consentimiento.")
                else -> ReviewServiceResult.Failure("El API respondió con error (${httpError.code()}).")
            }
        } catch (ioError: IOException) {
            ReviewServiceResult.Failure(
                ioError.message ?: "No fue posible conectar con el API de LUMA.",
            )
        } catch (unexpected: IllegalArgumentException) {
            ReviewServiceResult.Failure(
                unexpected.message ?: "Respuesta inesperada del servidor.",
            )
        }
    }

    companion object {
        fun createOrDefault(
            baseUrl: String,
            accessTokenProvider: AccessTokenProvider,
            isAuthenticatedProvider: () -> Boolean,
        ): ClinicalReviewRepository {
            if (
                baseUrl.isBlank() ||
                !(baseUrl.startsWith("http://") || baseUrl.startsWith("https://")) ||
                !baseUrl.endsWith("/")
            ) {
                return UnconfiguredClinicalReviewRepository
            }
            val api = Retrofit.Builder()
                .baseUrl(baseUrl)
                .addConverterFactory(GsonConverterFactory.create(Gson()))
                .build()
                .create(ClinicalReviewHttpApi::class.java)
            return RetrofitClinicalReviewRepository(
                baseUrl = baseUrl,
                api = api,
                accessTokenProvider = accessTokenProvider,
                isAuthenticatedProvider = isAuthenticatedProvider,
            )
        }
    }
}