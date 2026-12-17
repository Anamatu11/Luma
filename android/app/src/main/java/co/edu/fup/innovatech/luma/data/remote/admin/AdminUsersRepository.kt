package co.edu.fup.innovatech.luma.data.remote.admin

import androidx.annotation.StringRes
import co.edu.fup.innovatech.luma.R
import co.edu.fup.innovatech.luma.BuildConfig
import co.edu.fup.innovatech.luma.data.remote.AccessTokenProvider
import co.edu.fup.innovatech.luma.domain.model.UserRole
import com.google.gson.GsonBuilder
import com.google.gson.annotations.SerializedName
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.Path
import java.io.IOException

/** Cuenta de LUMA vista por el Administrador (sin identidad OIDC). */
data class AdminUser(
    val id: String,
    val displayName: String,
    val role: UserRole,
    val healthFacility: String?,
    val isActive: Boolean,
    /** Fecha de creación de la cuenta en LUMA (ISO-8601). */
    val createdAt: String = "",
)

/** Cambios sobre una cuenta; null significa "no cambiar". */
data class AdminUserChanges(
    val role: UserRole? = null,
    val healthFacility: String? = null,
    val isActive: Boolean? = null,
)

sealed interface AdminUsersResult<out T> {
    data class Success<T>(val value: T) : AdminUsersResult<T>
    data object SignInRequired : AdminUsersResult<Nothing>
    data object Forbidden : AdminUsersResult<Nothing>

    /** La API rechazó el cambio con un motivo para mostrar (409, 422, 404). */
    data class Rejected(@StringRes val message: Int) : AdminUsersResult<Nothing>

    /** Sin conexión o error de la API; [httpCode] completa el texto si hubo respuesta. */
    data class Unavailable(@StringRes val message: Int, val httpCode: Int? = null) : AdminUsersResult<Nothing>
}

internal interface AdminUsersHttpApi {
    @GET("api/v1/admin/users")
    suspend fun users(@Header("Authorization") authorization: String): List<AdminUserDto>

    @PATCH("api/v1/admin/users/{id}")
    suspend fun update(
        @Header("Authorization") authorization: String,
        @Path("id") id: String,
        @Body changes: AdminUserChangesDto,
    ): AdminUserDto
}

internal data class AdminUserDto(
    val id: String,
    @SerializedName("display_name") val displayName: String,
    val role: String,
    @SerializedName("health_facility") val healthFacility: String?,
    @SerializedName("is_active") val isActive: Boolean,
    @SerializedName("created_at") val createdAt: String? = null,
) {
    fun toDomain(): AdminUser? {
        val parsedRole = UserRole.entries.firstOrNull { it.name == role } ?: return null
        return AdminUser(id, displayName, parsedRole, healthFacility, isActive, createdAt.orEmpty())
    }
}

/** Solo se serializan los campos no nulos: la API aplica únicamente lo enviado. */
internal data class AdminUserChangesDto(
    val role: String?,
    @SerializedName("health_facility") val healthFacility: String?,
    @SerializedName("is_active") val isActive: Boolean?,
)

/** Gestión de cuentas para el Administrador autenticado. */
class AdminUsersRepository internal constructor(
    private val api: AdminUsersHttpApi,
    private val accessTokenProvider: AccessTokenProvider,
    private val isAuthenticated: () -> Boolean,
) {
    suspend fun users(): AdminUsersResult<List<AdminUser>> = call { bearer ->
        api.users(bearer).mapNotNull(AdminUserDto::toDomain)
    }

    suspend fun update(id: String, changes: AdminUserChanges): AdminUsersResult<AdminUser> = call { bearer ->
        api.update(
            bearer,
            id,
            AdminUserChangesDto(changes.role?.name, changes.healthFacility, changes.isActive),
        ).toDomain() ?: throw IOException("La API devolvió un rol desconocido")
    }

    private suspend fun <T> call(block: suspend (String) -> T): AdminUsersResult<T> {
        if (!isAuthenticated()) return AdminUsersResult.SignInRequired
        return try {
            AdminUsersResult.Success(block("Bearer ${accessTokenProvider.freshAccessToken()}"))
        } catch (error: HttpException) {
            when (error.code()) {
                401 -> AdminUsersResult.SignInRequired
                403 -> AdminUsersResult.Forbidden
                404 -> AdminUsersResult.Rejected(R.string.admin_error_account_missing)
                409 -> AdminUsersResult.Rejected(R.string.admin_error_self_change)
                422 -> AdminUsersResult.Rejected(R.string.admin_error_promoter_site)
                else -> AdminUsersResult.Unavailable(R.string.auth_error_api_http, error.code())
            }
        } catch (error: IOException) {
            AdminUsersResult.Unavailable(R.string.admin_error_api_unreachable)
        }
    }

    companion object {
        fun create(
            accessTokenProvider: AccessTokenProvider,
            isAuthenticated: () -> Boolean,
            baseUrl: String = BuildConfig.LUMA_API_BASE_URL,
        ): AdminUsersRepository? {
            if (
                baseUrl.isBlank() ||
                !(baseUrl.startsWith("http://") || baseUrl.startsWith("https://")) ||
                !baseUrl.endsWith("/")
            ) {
                return null
            }
            val api = Retrofit.Builder()
                .baseUrl(baseUrl)
                .addConverterFactory(GsonConverterFactory.create(GsonBuilder().create()))
                .build()
                .create(AdminUsersHttpApi::class.java)
            return AdminUsersRepository(api, accessTokenProvider, isAuthenticated)
        }
    }
}
