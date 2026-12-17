package co.edu.fup.innovatech.luma.data.remote.admin

import androidx.annotation.StringRes
import co.edu.fup.innovatech.luma.R
import co.edu.fup.innovatech.luma.BuildConfig
import co.edu.fup.innovatech.luma.data.remote.AccessTokenProvider
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query
import java.io.IOException
import java.time.Instant

/** Conteo agregado de una sede, sin datos personales (`GET /api/v1/reviews/facility-summary`). */
data class FacilitySummary(
    val healthFacility: String,
    val healthFacilityCode: String?,
    val received: Int,
    val pendingReview: Int,
    val reviewed: Int,
    val confirmed: Int,
    val corrected: Int,
    /** La API no cuenta personas únicas hasta que exista un método anonimizado aprobado. */
    val uniquePeopleLabel: String?,
)

sealed interface FacilitySummaryResult {
    data class Loaded(val facilities: List<FacilitySummary>) : FacilitySummaryResult

    /** Sin sesión OIDC: los perfiles de prueba no autorizan llamadas a la API. */
    data object SignInRequired : FacilitySummaryResult

    /** La cuenta no tiene el rol de Administrador en LUMA. */
    data object Forbidden : FacilitySummaryResult

    data class Unavailable(@StringRes val message: Int, val httpCode: Int? = null) : FacilitySummaryResult
}

internal interface FacilitySummaryHttpApi {
    @GET("api/v1/reviews/facility-summary")
    suspend fun facilitySummary(
        @Header("Authorization") authorization: String,
        @Query("received_from") receivedFrom: String?,
        @Query("received_to") receivedTo: String?,
    ): List<FacilitySummaryDto>
}

internal data class FacilitySummaryDto(
    @SerializedName("health_facility") val healthFacility: String,
    @SerializedName("health_facility_code") val healthFacilityCode: String?,
    @SerializedName("received_count") val receivedCount: Int,
    @SerializedName("pending_review_count") val pendingReviewCount: Int,
    @SerializedName("reviewed_count") val reviewedCount: Int,
    @SerializedName("confirmed_count") val confirmedCount: Int,
    @SerializedName("corrected_count") val correctedCount: Int,
    @SerializedName("unique_people_label") val uniquePeopleLabel: String?,
) {
    fun toDomain() = FacilitySummary(
        healthFacility = healthFacility,
        healthFacilityCode = healthFacilityCode,
        received = receivedCount,
        pendingReview = pendingReviewCount,
        reviewed = reviewedCount,
        confirmed = confirmedCount,
        corrected = correctedCount,
        uniquePeopleLabel = uniquePeopleLabel,
    )
}

/** F3.2: métricas por sede para el Administrador autenticado. */
class FacilitySummaryRepository internal constructor(
    private val api: FacilitySummaryHttpApi,
    private val accessTokenProvider: AccessTokenProvider,
    private val isAuthenticated: () -> Boolean,
) {
    suspend fun load(receivedFrom: Instant?, receivedTo: Instant?): FacilitySummaryResult {
        if (!isAuthenticated()) return FacilitySummaryResult.SignInRequired
        return try {
            val token = accessTokenProvider.freshAccessToken()
            val facilities = api.facilitySummary(
                authorization = "Bearer $token",
                receivedFrom = receivedFrom?.toString(),
                receivedTo = receivedTo?.toString(),
            ).map(FacilitySummaryDto::toDomain)
            FacilitySummaryResult.Loaded(facilities)
        } catch (error: HttpException) {
            when (error.code()) {
                401 -> FacilitySummaryResult.SignInRequired
                403 -> FacilitySummaryResult.Forbidden
                else -> FacilitySummaryResult.Unavailable(R.string.auth_error_api_http, error.code())
            }
        } catch (error: IOException) {
            FacilitySummaryResult.Unavailable(R.string.admin_error_api_unreachable)
        }
    }

    companion object {
        /** null si la URL de la API no está configurada. */
        fun create(
            accessTokenProvider: AccessTokenProvider,
            isAuthenticated: () -> Boolean,
            baseUrl: String = BuildConfig.LUMA_API_BASE_URL,
        ): FacilitySummaryRepository? {
            if (
                baseUrl.isBlank() ||
                !(baseUrl.startsWith("http://") || baseUrl.startsWith("https://")) ||
                !baseUrl.endsWith("/")
            ) {
                return null
            }
            val api = Retrofit.Builder()
                .baseUrl(baseUrl)
                .addConverterFactory(GsonConverterFactory.create(Gson()))
                .build()
                .create(FacilitySummaryHttpApi::class.java)
            return FacilitySummaryRepository(api, accessTokenProvider, isAuthenticated)
        }
    }
}
