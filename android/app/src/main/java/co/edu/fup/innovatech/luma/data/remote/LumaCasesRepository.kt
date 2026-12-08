package co.edu.fup.innovatech.luma.data.remote

import co.edu.fup.innovatech.luma.domain.model.UserRole
import co.edu.fup.innovatech.luma.domain.model.UserSession
import com.google.gson.annotations.SerializedName
import retrofit2.http.GET
import retrofit2.http.Header
import java.io.IOException

data class PromoterCaseSummary(
    val id: String,
    val healthFacility: String,
    val bodyZone: String,
    val predictedClass: String?,
    val status: PromoterCaseStatus,
    val capturedAt: String,
    val imageAvailable: Boolean,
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
}

internal interface LumaCasesHttpApi {
    @GET("api/v1/auth/me")
    suspend fun currentUser(@Header("Authorization") authorization: String): UserResponseDto

    @GET("api/v1/cases/mine")
    suspend fun myCases(@Header("Authorization") authorization: String): List<MyCaseResponseDto>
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
            )
        }

    private fun bearerToken(accessToken: String): String {
        if (accessToken.isBlank()) throw IOException("No hay un token de acceso disponible")
        return "Bearer $accessToken"
    }
}
