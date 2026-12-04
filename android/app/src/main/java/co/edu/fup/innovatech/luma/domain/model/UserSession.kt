package co.edu.fup.innovatech.luma.domain.model

/** Identidad validada por el proveedor de autenticación; nunca se construye desde un rol elegido en la app. */
data class UserSession(
    val userId: String,
    val displayName: String,
    val role: UserRole,
)
