package co.edu.fup.innovatech.luma.ui.i18n

import androidx.annotation.StringRes
import co.edu.fup.innovatech.luma.R
import co.edu.fup.innovatech.luma.domain.model.BodyZone
import co.edu.fup.innovatech.luma.domain.model.ConsentSignerIssue
import co.edu.fup.innovatech.luma.domain.model.EvolutionUnit
import co.edu.fup.innovatech.luma.domain.model.RoleFeature
import co.edu.fup.innovatech.luma.domain.model.SuggestedAction
import co.edu.fup.innovatech.luma.domain.model.UserRole

/*
 * Textos visibles de los valores del dominio. El dominio no conoce idiomas: cada pantalla convierte
 * el valor en un recurso de texto, que Android resuelve en español (values) o inglés (values-en).
 */

@StringRes
fun UserRole.labelRes(): Int = when (this) {
    UserRole.HEALTH_WORKER -> R.string.role_health_worker
    UserRole.CLINICAL_REVIEWER -> R.string.role_clinical_reviewer
    UserRole.ADMIN -> R.string.role_admin
}

@StringRes
fun RoleFeature.labelRes(): Int = when (this) {
    RoleFeature.CAPTURE_CASE -> R.string.feature_capture_case
    RoleFeature.VIEW_OWN_CASES -> R.string.feature_own_cases
    RoleFeature.REVIEW_CASES -> R.string.feature_review_cases
    RoleFeature.VIEW_EQUITY -> R.string.feature_equity
    RoleFeature.VIEW_MODEL_VERSIONS -> R.string.feature_versions
    RoleFeature.MANAGE_USERS -> R.string.feature_users
    RoleFeature.VIEW_HEALTH_FACILITIES -> R.string.feature_facilities
    RoleFeature.SYSTEM_SETTINGS -> R.string.feature_settings
}

@StringRes
fun SuggestedAction.labelRes(): Int = when (this) {
    SuggestedAction.PRIORITY_MEDICAL_EVALUATION -> R.string.action_priority
    SuggestedAction.NON_URGENT_MEDICAL_EVALUATION -> R.string.action_non_urgent
    SuggestedAction.NO_CONSULTATION_NEEDED -> R.string.action_none
}

@StringRes
fun BodyZone.labelRes(): Int = when (this) {
    BodyZone.HEAD_NECK -> R.string.body_zone_head_neck
    BodyZone.TRUNK -> R.string.body_zone_trunk
    BodyZone.RIGHT_ARM -> R.string.body_zone_right_arm
    BodyZone.LEFT_ARM -> R.string.body_zone_left_arm
    BodyZone.RIGHT_LEG -> R.string.body_zone_right_leg
    BodyZone.LEFT_LEG -> R.string.body_zone_left_leg
}

/** Nombre de la unidad en los selectores (Días, Semanas…). */
@StringRes
fun EvolutionUnit.labelRes(): Int = when (this) {
    EvolutionUnit.DAYS -> R.string.unit_days
    EvolutionUnit.WEEKS -> R.string.unit_weeks
    EvolutionUnit.MONTHS -> R.string.unit_months
    EvolutionUnit.YEARS -> R.string.unit_years
}

@StringRes
fun ConsentSignerIssue.messageRes(): Int = when (this) {
    ConsentSignerIssue.MINOR_NEEDS_REPRESENTATIVE -> R.string.intake_signer_minor
    ConsentSignerIssue.ADULT_MUST_SIGN -> R.string.intake_signer_adult
}
