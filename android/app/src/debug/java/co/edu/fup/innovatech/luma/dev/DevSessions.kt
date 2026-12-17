package co.edu.fup.innovatech.luma.dev

import co.edu.fup.innovatech.luma.domain.model.UserRole
import co.edu.fup.innovatech.luma.domain.model.UserSession

/**
 * Sesiones de prueba, una por rol. SOLO existen en compilaciones debug (src/debug):
 * no son autenticación y nunca llegan al APK de producción.
 */
object DevSessions {
    val all: List<UserSession> = UserRole.entries.map { role ->
        UserSession(
            userId = "dev-${role.name.lowercase()}",
            displayName = "${role.name.lowercase()} de prueba",
            role = role,
        )
    }

    fun forRole(role: UserRole): UserSession = all.first { it.role == role }
}
