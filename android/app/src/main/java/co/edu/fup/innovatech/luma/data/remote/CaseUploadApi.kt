package co.edu.fup.innovatech.luma.data.remote

import co.edu.fup.innovatech.luma.BuildConfig
import co.edu.fup.innovatech.luma.domain.model.Classification
import co.edu.fup.innovatech.luma.domain.model.LesionClass
import co.edu.fup.innovatech.luma.domain.model.SkinCase
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import okhttp3.MediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import java.io.IOException
import java.time.Instant
import java.util.concurrent.TimeUnit

/** Resultado de enviar un caso a `POST /api/v1/cases`. */
sealed interface UploadOutcome {
    /** 201 (creado) o 200 (ya existía con los mismos datos): el caso está en el servidor. */
    data object Accepted : UploadOutcome

    /** Rechazo permanente (datos inválidos o conflicto de identificador): no se reintenta. */
    data class Rejected(val reason: String) : UploadOutcome

    /** La cuenta no está autorizada: se espera a que el usuario vuelva a iniciar sesión. */
    data object Unauthorized : UploadOutcome

    /** Falla temporal (servidor o red): se reintenta más tarde. */
    data class Retry(val reason: String) : UploadOutcome
}

fun uploadOutcomeFor(statusCode: Int): UploadOutcome = when (statusCode) {
    200, 201 -> UploadOutcome.Accepted
    401, 403 -> UploadOutcome.Unauthorized
    408, 429 -> UploadOutcome.Retry("El servidor pidió reintentar ($statusCode)")
    409 -> UploadOutcome.Rejected("El identificador del caso ya fue usado con otros datos")
    413 -> UploadOutcome.Rejected("La foto o la firma exceden el tamaño permitido")
    415 -> UploadOutcome.Rejected("El formato de la foto o la firma no es válido")
    422 -> UploadOutcome.Rejected("El servidor rechazó los datos del caso")
    in 500..599 -> UploadOutcome.Retry("Error temporal del servidor ($statusCode)")
    else -> UploadOutcome.Rejected("Respuesta inesperada del servidor ($statusCode)")
}

/**
 * JSON de `case_json` con el contrato de `api/app/schemas/case.py`. No incluye el nombre del
 * paciente ni el del testigo más allá de lo que exige el consentimiento verbal.
 */
fun caseUploadJson(case: SkinCase): String {
    val intake = case.intake
    val json = JsonObject().apply {
        addProperty("id", case.id)
        addProperty("health_facility", intake.healthFacility)
        addProperty("health_facility_code", intake.healthFacilityCode)
        addProperty("body_zone", intake.bodyZone.name)
        addProperty("evolution", intake.evolution.name)
        addProperty("evolution_amount", intake.evolutionAmount)
        addProperty("evolution_unit", intake.evolutionUnit?.name)
        addProperty("approx_age", intake.approxAge)
        addProperty("approx_age_unit", intake.approxAgeUnit.name)
        addProperty("sex", intake.sex.name)
        addProperty("consent_analysis", intake.consentAnalysis)
        addProperty("consent_research", intake.consentResearch)
        addProperty("consent_method", intake.consentMethod.name)
        intake.consentSigner?.let { addProperty("consent_signer", it.name) }
        addProperty("witness_name", intake.witnessName)
        addProperty("consent_text_version", intake.consentTextVersion)
        addProperty("consent_recorded_at", Instant.ofEpochMilli(intake.consentRecordedAt).toString())
        addProperty(
            "predicted_class",
            (case.classification as? Classification.Conclusive)?.lesion?.name,
        )
        addProperty("score_malignant", case.classification.scores[LesionClass.MALIGNANT])
        addProperty("score_benign", case.classification.scores[LesionClass.BENIGN])
        addProperty("score_non_neoplastic", case.classification.scores[LesionClass.NON_NEOPLASTIC])
        addProperty("model_version", case.modelVersion)
        addProperty("captured_at", Instant.ofEpochMilli(case.createdAt).toString())
    }
    // predicted_class es obligatorio en la API aunque sea null (no concluyente).
    return GsonBuilder().serializeNulls().create().toJson(json)
}

internal interface CaseUploadHttpApi {
    @Multipart
    @POST("api/v1/cases")
    suspend fun upload(
        @Header("Authorization") authorization: String,
        @Part caseJson: MultipartBody.Part,
        @Part image: MultipartBody.Part?,
        @Part signature: MultipartBody.Part?,
    ): Response<ResponseBody>
}

/** Envía casos a la API con su foto y, si el consentimiento fue por firma, la imagen de la firma. */
internal class CaseUploader(private val api: CaseUploadHttpApi) {
    suspend fun upload(
        accessToken: String,
        case: SkinCase,
        imageJpeg: ByteArray,
        signaturePng: ByteArray?,
    ): UploadOutcome {
        if (accessToken.isBlank()) return UploadOutcome.Unauthorized
        val response = try {
            api.upload(
                authorization = "Bearer $accessToken",
                caseJson = MultipartBody.Part.createFormData("case_json", caseUploadJson(case)),
                image = MultipartBody.Part.createFormData(
                    "image_file",
                    "lesion.jpg",
                    RequestBody.create(JPEG, imageJpeg),
                ),
                signature = signaturePng?.let {
                    MultipartBody.Part.createFormData(
                        "signature_file",
                        "signature.png",
                        RequestBody.create(PNG, it),
                    )
                },
            )
        } catch (error: IOException) {
            return UploadOutcome.Retry(error.localizedMessage ?: "Sin conexión con el servidor")
        }
        response.errorBody()?.close()
        response.body()?.close()
        return uploadOutcomeFor(response.code())
    }

    companion object {
        private val JPEG: MediaType = MediaType.get("image/jpeg")
        private val PNG: MediaType = MediaType.get("image/png")

        /** null si la URL del API no está configurada. */
        fun create(baseUrl: String = BuildConfig.LUMA_API_BASE_URL): CaseUploader? {
            if (
                baseUrl.isBlank() ||
                !(baseUrl.startsWith("http://") || baseUrl.startsWith("https://")) ||
                !baseUrl.endsWith("/")
            ) {
                return null
            }
            val client = OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .build()
            val api = Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .build()
                .create(CaseUploadHttpApi::class.java)
            return CaseUploader(api)
        }
    }
}
