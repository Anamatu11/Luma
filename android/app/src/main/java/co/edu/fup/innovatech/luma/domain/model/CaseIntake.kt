package co.edu.fup.innovatech.luma.domain.model

import java.util.UUID

enum class BodyZone {
    HEAD_NECK,
    TRUNK,
    RIGHT_ARM,
    LEFT_ARM,
    RIGHT_LEG,
    LEFT_LEG,
}

enum class Evolution {
    UNDER_1_MONTH,
    FROM_1_TO_6_MONTHS,
    OVER_6_MONTHS,
    UNKNOWN,
}

enum class EvolutionUnit {
    DAYS,
    WEEKS,
    MONTHS,
    YEARS,
}

fun evolutionForDuration(amount: Int, unit: EvolutionUnit): Evolution {
    require(amount in 1..9999) { "La duración debe estar entre 1 y 9999 unidades" }
    val approximateDays = amount.toLong() * when (unit) {
        EvolutionUnit.DAYS -> 1
        EvolutionUnit.WEEKS -> 7
        EvolutionUnit.MONTHS -> 30
        EvolutionUnit.YEARS -> 365
    }
    return when {
        approximateDays < 30 -> Evolution.UNDER_1_MONTH
        approximateDays <= 180 -> Evolution.FROM_1_TO_6_MONTHS
        else -> Evolution.OVER_6_MONTHS
    }
}

private fun maximumApproximateAge(unit: EvolutionUnit) = when (unit) {
    EvolutionUnit.DAYS -> 110 * 365
    EvolutionUnit.WEEKS -> 110 * 365 / 7
    EvolutionUnit.MONTHS -> 110 * 12
    EvolutionUnit.YEARS -> 110
}

fun isValidApproximateAge(amount: Int, unit: EvolutionUnit): Boolean =
    amount in 0..maximumApproximateAge(unit)

enum class Sex {
    FEMALE,
    MALE,
    UNDISCLOSED,
}

internal fun isCanonicalUuid(id: String): Boolean =
    runCatching { UUID.fromString(id).toString() == id }.getOrDefault(false)

enum class ConsentMethod {
    SIGNATURE,
    VERBAL_WITH_WITNESS,
}

/** Quién autoriza y firma el consentimiento. */
enum class ConsentSigner {
    /** La persona mayor de edad (Ley 1996 de 2019: decide por sí misma). */
    SELF,

    /** Madre, padre o representante legal de un menor de 18 años (Decreto 1377 de 2013, art. 12). */
    LEGAL_REPRESENTATIVE,
}

private const val ADULT_AGE_DAYS = 18 * 365

/** Edad aproximada en días; las mismas equivalencias que usa la duración de la lesión. */
private fun approximateDays(amount: Int, unit: EvolutionUnit): Long = amount.toLong() * when (unit) {
    EvolutionUnit.DAYS -> 1
    EvolutionUnit.WEEKS -> 7
    EvolutionUnit.MONTHS -> 30
    EvolutionUnit.YEARS -> 365
}

fun isMinorAge(amount: Int, unit: EvolutionUnit): Boolean = approximateDays(amount, unit) < ADULT_AGE_DAYS

/**
 * Un menor solo puede ser autorizado por su representante legal; un adulto autoriza por sí
 * mismo. Devuelve null si coincide, o el mensaje para el promotor si no.
 */
fun consentSignerMismatch(signer: ConsentSigner, approxAge: Int, unit: EvolutionUnit): String? =
    when (consentSignerIssue(signer, approxAge, unit)) {
        ConsentSignerIssue.MINOR_NEEDS_REPRESENTATIVE ->
            "Es menor de 18 años: el consentimiento debe firmarlo su madre, padre o representante legal."
        ConsentSignerIssue.ADULT_MUST_SIGN ->
            "Es mayor de edad: debe autorizar y firmar la propia persona."
        null -> null
    }

/** Por qué no coincide quién firma con la edad; la pantalla lo muestra en el idioma elegido. */
enum class ConsentSignerIssue {
    MINOR_NEEDS_REPRESENTATIVE,
    ADULT_MUST_SIGN,
}

fun consentSignerIssue(signer: ConsentSigner, approxAge: Int, unit: EvolutionUnit): ConsentSignerIssue? {
    val minor = isMinorAge(approxAge, unit)
    return when {
        minor && signer == ConsentSigner.SELF -> ConsentSignerIssue.MINOR_NEEDS_REPRESENTATIVE
        !minor && signer == ConsentSigner.LEGAL_REPRESENTATIVE -> ConsentSignerIssue.ADULT_MUST_SIGN
        else -> null
    }
}

data class CaseIntake(
    val id: String,
    val healthFacility: String,
    val bodyZone: BodyZone,
    val evolution: Evolution,
    val approxAge: Int,
    val approxAgeUnit: EvolutionUnit = EvolutionUnit.YEARS,
    val sex: Sex,
    val consentAnalysis: Boolean,
    val consentResearch: Boolean,
    val consentMethod: ConsentMethod,
    /** Null solo en borradores con texto anterior a v5, que no preguntaba quién firma. */
    val consentSigner: ConsentSigner? = null,
    val witnessName: String? = null,
    val signatureEvidencePath: String? = null,
    val consentTextVersion: String = CONSENT_TEXT_VERSION,
    val consentRecordedAt: Long,
    val healthFacilityCode: String? = null,
    val evolutionAmount: Int? = null,
    val evolutionUnit: EvolutionUnit? = null,
) {
    init {
        require(isCanonicalUuid(id)) { "El id del caso debe ser un UUID en minúsculas" }
        require(healthFacility.isNotBlank()) { "La sede de salud es obligatoria" }
        require(healthFacility.length <= 250) { "La sede de salud excede 250 caracteres" }
        require(healthFacilityCode == null || healthFacilityCode.length <= 20) {
            "El código REPS excede 20 caracteres"
        }
        require(isValidApproximateAge(approxAge, approxAgeUnit)) {
            "La edad aproximada debe ser equivalente a 110 años o menos"
        }
        require((evolutionAmount == null) == (evolutionUnit == null)) {
            "La duración exacta requiere cantidad y unidad"
        }
        if (evolutionAmount != null && evolutionUnit != null) {
            require(evolution == evolutionForDuration(evolutionAmount, evolutionUnit)) {
                "La categoría debe corresponder a la duración exacta"
            }
        }
        require(consentAnalysis) { "Se requiere autorización para el análisis" }
        require(consentTextVersion.isNotBlank()) { "Debe indicarse la versión del consentimiento" }
        if (consentSigner == null) {
            require(consentTextVersion in LEGACY_CONSENT_TEXT_VERSIONS) {
                "Debe indicarse quién autoriza el consentimiento"
            }
        } else {
            consentSignerMismatch(consentSigner, approxAge, approxAgeUnit)?.let { message ->
                throw IllegalArgumentException(message)
            }
        }
        require(consentRecordedAt > 0) { "La fecha del consentimiento no es válida" }
        when (consentMethod) {
            ConsentMethod.SIGNATURE -> require(!signatureEvidencePath.isNullOrBlank()) {
                "La firma del consentimiento es obligatoria"
            }
            ConsentMethod.VERBAL_WITH_WITNESS -> require(!witnessName.isNullOrBlank()) {
                "El nombre del testigo es obligatorio"
            }
        }
    }

    companion object {
        /** v5: autorización opcional y separada para entrenar la IA; firma de representante legal. */
        const val CONSENT_TEXT_VERSION = "v5"

        /** Textos que no preguntaban quién firma; sus casos pueden no tener [consentSigner]. */
        val LEGACY_CONSENT_TEXT_VERSIONS = setOf("v1", "v2", "v3", "v4")
    }
}
