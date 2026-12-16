package co.edu.fup.innovatech.luma.data.remote

import co.edu.fup.innovatech.luma.domain.model.SuggestedAction
import co.edu.fup.innovatech.luma.domain.model.UserRole
import co.edu.fup.innovatech.luma.domain.model.UserSession
import com.google.gson.annotations.SerializedName
import retrofit2.http.GET
import okhttp3.ResponseBody
import retrofit2.http.Header
import retrofit2.http.Path
import java.io.IOException

data class PromoterCaseSummary(
    val id: String,
    val healthFacility: String,
    val bodyZone: String,
    val predictedClass: String?,
    val status: PromoterCaseStatus,
    val capturedAt: String,
    val imageAvailable: Boolean,
    val healthFacilityCode: String? = null,
    val evolutionAmount: Int? = null,
    val evolutionUnit: String? = null,
    val approxAge: Int? = null,
    val approxAgeUnit: String? = null,
    val sex: String? = null,
    val receivedAt: String? = null,
    /** Acción sugerida por el dermatólogo; null mientras no se revise. */
    val suggestedAction: SuggestedAction? = null,
    val reviewedAt: String? = null,
)

enum class PromoterCaseStatus {
    SUBMITTED,
    REVIEWED,
}

fun interface AccessTokenProvider {
    suspend fun freshAccessToken(): String
}

interface LumaCasesRepository {
    suspend fun currentUser(accessToken: String): UserSession
    suspend fun myCases(accessToken: String): List<PromoterCaseSummary>

    /** Foto de un caso propio (solo el Promotor dueño o el Especialista pueden verla). */
    suspend fun caseImage(accessToken: String, caseId: String): ByteArray
}

internal interface LumaCasesHttpApi {
    @GET("api/v1/auth/me")
    suspend fun currentUser(@Header("Authorization") authorization: String): UserResponseDto

    @GET("api/v1/cases/mine")
    suspend fun myCases(@Header("Authorization") authorization: String): List<MyCaseResponseDto>

    @GET("api/v1/cases/{caseId}/image")
    suspend fun caseImage(
        @Header("Authorization") authorization: String,
        @Path("caseId") caseId: String,
    ): ResponseBody
}

internal data class UserResponseDto(
    val id: String,
    @SerializedName("display_name") val displayName: String,
    val role: String,
)

internal data class MyCaseResponseDto(
    val id: String,
    @SerializedName("health_facility") val healthFacility: String,
    @SerializedName("body_zone") val bodyZone: String,
    @SerializedName("predicted_class") val predictedClass: String?,
    val status: String,
    @SerializedName("captured_at") val capturedAt: String,
    @SerializedName("image_available") val imageAvailable: Boolean,
    @SerializedName("health_facility_code") val healthFacilityCode: String? = null,
    @SerializedName("evolution_amount") val evolutionAmount: Int? = null,
    @SerializedName("evolution_unit") val evolutionUnit: String? = null,
    @SerializedName("approx_age") val approxAge: Int? = null,
    @SerializedName("approx_age_unit") val approxAgeUnit: String? = null,
    val sex: String? = null,
    @SerializedName("received_at") val receivedAt: String? = null,
    @SerializedName("suggested_action") val suggestedAction: String? = null,
    @SerializedName("reviewed_at") val reviewedAt: String? = null,
)

internal class RetrofitLumaCasesRepository(
    private val api: LumaCasesHttpApi,
) : LumaCasesRepository {
    override suspend fun currentUser(accessToken: String): UserSession {
        val response = api.currentUser(bearerToken(accessToken))
        val role = UserRole.entries.firstOrNull { it.name == response.role }
            ?: throw IOException("La API devolvió un rol de usuario desconocido")
        return UserSession(
            userId = response.id,
            displayName = response.displayName,
            role = role,
        )
    }

    override suspend fun myCases(accessToken: String): List<PromoterCaseSummary> =
        api.myCases(bearerToken(accessToken)).map { response ->
            val status = PromoterCaseStatus.entries.firstOrNull { it.name == response.status }
                ?: throw IOException("La API devolvió un estado de caso desconocido")
            PromoterCaseSummary(
                id = response.id,
                healthFacility = response.healthFacility,
                bodyZone = response.bodyZone,
                predictedClass = response.predictedClass,
                status = status,
                capturedAt = response.capturedAt,
                imageAvailable = response.imageAvailable,
                healthFacilityCode = response.healthFacilityCode,
                evolutionAmount = response.evolutionAmount,
                evolutionUnit = response.evolutionUnit,
                approxAge = response.approxAge,
                approxAgeUnit = response.approxAgeUnit,
                sex = response.sex,
                receivedAt = response.receivedAt,
                suggestedAction = response.suggestedAction?.let { raw ->
                    SuggestedAction.entries.firstOrNull { it.name == raw }
                        ?: throw IOException("La API devolvió una acción sugerida desconocida")
                },
                reviewedAt = response.reviewedAt,
            )
        }

    override suspend fun caseImage(accessToken: String, caseId: String): ByteArray =
        api.caseImage(bearerToken(accessToken), caseId).use { it.bytes() }

    private fun bearerToken(accessToken: String): String {
        if (accessToken.isBlank()) throw IOException("No hay un token de acceso disponible")
        return "Bearer $accessToken"
    }
}
