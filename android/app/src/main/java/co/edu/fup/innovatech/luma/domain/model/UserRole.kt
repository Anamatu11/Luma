package co.edu.fup.innovatech.luma.domain.model

enum class UserRole(val displayName: String) {
    HEALTH_WORKER("Promotor"),
    CLINICAL_REVIEWER("Especialista"),
    ADMIN("Administrador"),
}

enum class RoleFeature(val title: String) {
    CAPTURE_CASE("Registrar caso"),
    VIEW_OWN_CASES("Mis casos"),
    REVIEW_CASES("Bandeja de revisión"),
    VIEW_EQUITY("Panel de equidad"),
    VIEW_MODEL_VERSIONS("Versiones"),
    MANAGE_USERS("Usuarios y roles"),
    VIEW_HEALTH_FACILITIES("Puestos de salud"),
    SYSTEM_SETTINGS("Configuración"),
}

fun UserRole.canAccess(feature: RoleFeature): Boolean = when (this) {
    UserRole.HEALTH_WORKER ->
        feature == RoleFeature.CAPTURE_CASE || feature == RoleFeature.VIEW_OWN_CASES
    UserRole.CLINICAL_REVIEWER -> feature == RoleFeature.REVIEW_CASES
    UserRole.ADMIN ->
        feature == RoleFeature.VIEW_EQUITY ||
            feature == RoleFeature.VIEW_MODEL_VERSIONS ||
            feature == RoleFeature.MANAGE_USERS ||
            feature == RoleFeature.VIEW_HEALTH_FACILITIES ||
            feature == RoleFeature.SYSTEM_SETTINGS
}
