package co.edu.fup.innovatech.luma.domain.model

/** Roles de LUMA. Sus nombres visibles están en `ui/i18n/DomainLabels.kt` (español e inglés). */
enum class UserRole {
    HEALTH_WORKER,
    CLINICAL_REVIEWER,
    ADMIN,
}

enum class RoleFeature {
    CAPTURE_CASE,
    VIEW_OWN_CASES,
    REVIEW_CASES,
    VIEW_EQUITY,
    VIEW_MODEL_VERSIONS,
    MANAGE_USERS,
    VIEW_HEALTH_FACILITIES,
    SYSTEM_SETTINGS,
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
