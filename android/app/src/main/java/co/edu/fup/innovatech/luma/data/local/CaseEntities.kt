package co.edu.fup.innovatech.luma.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import co.edu.fup.innovatech.luma.domain.model.BodyZone
import co.edu.fup.innovatech.luma.domain.model.CaseIntake
import co.edu.fup.innovatech.luma.domain.model.ClassScores
import co.edu.fup.innovatech.luma.domain.model.Classification
import co.edu.fup.innovatech.luma.domain.model.ConsentMethod
import co.edu.fup.innovatech.luma.domain.model.ConsentSigner
import co.edu.fup.innovatech.luma.domain.model.Evolution
import co.edu.fup.innovatech.luma.domain.model.EvolutionUnit
import co.edu.fup.innovatech.luma.domain.model.LesionClass
import co.edu.fup.innovatech.luma.domain.model.Sex
import co.edu.fup.innovatech.luma.domain.model.SkinCase

@Entity(tableName = "case_intake_drafts")
data class CaseIntakeEntity(
    @PrimaryKey val id: String,
    val healthFacility: String,
    val healthFacilityCode: String?,
    /** Encrypted local draft only; omitted from domain cases and the sync queue. */
    val patientFullName: String?,
    val bodyZone: String,
    val evolution: String,
    val evolutionAmount: Int?,
    val evolutionUnit: String?,
    val approxAge: Int,
    val approxAgeUnit: String?,
    val sex: String,
    val consentAnalysis: Boolean,
    val consentResearch: Boolean,
    val consentMethod: String,
    val consentSigner: String? = null,
    val witnessName: String?,
    val signatureEvidencePath: String?,
    val consentTextVersion: String,
    val consentRecordedAt: Long,
) {
    fun toDomain() = CaseIntake(
        id = id,
        healthFacility = healthFacility,
        healthFacilityCode = healthFacilityCode,
        bodyZone = BodyZone.valueOf(bodyZone),
        evolution = Evolution.valueOf(evolution),
        evolutionAmount = evolutionAmount,
        evolutionUnit = evolutionUnit?.let(EvolutionUnit::valueOf),
        approxAge = approxAge,
        approxAgeUnit = approxAgeUnit?.let(EvolutionUnit::valueOf) ?: EvolutionUnit.YEARS,
        sex = Sex.valueOf(sex),
        consentAnalysis = consentAnalysis,
        consentResearch = consentResearch,
        consentMethod = ConsentMethod.valueOf(consentMethod),
        consentSigner = consentSigner?.let(ConsentSigner::valueOf),
        witnessName = witnessName,
        signatureEvidencePath = signatureEvidencePath,
        consentTextVersion = consentTextVersion,
        consentRecordedAt = consentRecordedAt,
    )

    companion object {
        fun fromDomain(intake: CaseIntake, patientFullName: String? = null): CaseIntakeEntity {
            require(patientFullName == null ||
                (patientFullName.isNotBlank() && patientFullName.length <= 200)
            ) { "El nombre completo debe tener entre 1 y 200 caracteres" }
            return CaseIntakeEntity(
                id = intake.id,
                healthFacility = intake.healthFacility,
                healthFacilityCode = intake.healthFacilityCode,
                patientFullName = patientFullName,
                bodyZone = intake.bodyZone.name,
                evolution = intake.evolution.name,
                evolutionAmount = intake.evolutionAmount,
                evolutionUnit = intake.evolutionUnit?.name,
                approxAge = intake.approxAge,
                approxAgeUnit = intake.approxAgeUnit.name,
                sex = intake.sex.name,
                consentAnalysis = intake.consentAnalysis,
                consentResearch = intake.consentResearch,
                consentMethod = intake.consentMethod.name,
                consentSigner = intake.consentSigner?.name,
                witnessName = intake.witnessName,
                signatureEvidencePath = intake.signatureEvidencePath,
                consentTextVersion = intake.consentTextVersion,
                consentRecordedAt = intake.consentRecordedAt,
            )
        }
    }
}

@Entity(tableName = "case_queue")
data class QueuedCaseEntity(
    @PrimaryKey val id: String,
    val imagePath: String,
    val healthFacility: String,
    val healthFacilityCode: String?,
    val bodyZone: String,
    val evolution: String,
    val evolutionAmount: Int?,
    val evolutionUnit: String?,
    val approxAge: Int,
    val approxAgeUnit: String?,
    val sex: String,
    val consentAnalysis: Boolean,
    val consentResearch: Boolean,
    val consentMethod: String,
    val consentSigner: String? = null,
    val witnessName: String?,
    val signatureEvidencePath: String?,
    val consentTextVersion: String,
    val consentRecordedAt: Long,
    val classificationType: String,
    val predictedClass: String?,
    val scoreMalignant: Float,
    val scoreBenign: Float,
    val scoreNonNeoplastic: Float,
    val modelVersion: String,
    val createdAt: Long,
    val syncedAt: Long? = null,
    /** Usuario de LUMA que creó el caso; solo esa cuenta puede enviarlo. */
    val ownerUserId: String? = null,
    /** Motivo del último rechazo permanente del servidor, si lo hubo. */
    val lastSyncError: String? = null,
) {
    fun toDomain(): SkinCase {
        val scores = ClassScores(
            mapOf(
                LesionClass.MALIGNANT to scoreMalignant,
                LesionClass.BENIGN to scoreBenign,
                LesionClass.NON_NEOPLASTIC to scoreNonNeoplastic,
            ),
        )
        val classification = when (classificationType) {
            "CONCLUSIVE" -> Classification.Conclusive(
                lesion = LesionClass.valueOf(requireNotNull(predictedClass)),
                scores = scores,
            )
            "INCONCLUSIVE" -> Classification.Inconclusive(scores)
            else -> error("Tipo de clasificación local no reconocido")
        }
        val intake = CaseIntakeEntity(
            id = id,
            healthFacility = healthFacility,
            healthFacilityCode = healthFacilityCode,
            patientFullName = null,
            bodyZone = bodyZone,
            evolution = evolution,
            evolutionAmount = evolutionAmount,
            evolutionUnit = evolutionUnit,
            approxAge = approxAge,
            approxAgeUnit = approxAgeUnit,
            sex = sex,
            consentAnalysis = consentAnalysis,
            consentResearch = consentResearch,
            consentMethod = consentMethod,
            consentSigner = consentSigner,
            witnessName = witnessName,
            signatureEvidencePath = signatureEvidencePath,
            consentTextVersion = consentTextVersion,
            consentRecordedAt = consentRecordedAt,
        ).toDomain()
        return SkinCase(
            id = id,
            imagePath = imagePath,
            intake = intake,
            classification = classification,
            modelVersion = modelVersion,
            createdAt = createdAt,
        )
    }

    companion object {
        fun fromDomain(case: SkinCase, ownerUserId: String? = null) = QueuedCaseEntity(
            id = case.id,
            imagePath = case.imagePath,
            healthFacility = case.intake.healthFacility,
            healthFacilityCode = case.intake.healthFacilityCode,
            bodyZone = case.intake.bodyZone.name,
            evolution = case.intake.evolution.name,
            evolutionAmount = case.intake.evolutionAmount,
            evolutionUnit = case.intake.evolutionUnit?.name,
            approxAge = case.intake.approxAge,
            approxAgeUnit = case.intake.approxAgeUnit.name,
            sex = case.intake.sex.name,
            consentAnalysis = case.intake.consentAnalysis,
            consentResearch = case.intake.consentResearch,
            consentMethod = case.intake.consentMethod.name,
            consentSigner = case.intake.consentSigner?.name,
            witnessName = case.intake.witnessName,
            signatureEvidencePath = case.intake.signatureEvidencePath,
            consentTextVersion = case.intake.consentTextVersion,
            consentRecordedAt = case.intake.consentRecordedAt,
            classificationType = when (case.classification) {
                is Classification.Conclusive -> "CONCLUSIVE"
                is Classification.Inconclusive -> "INCONCLUSIVE"
            },
            predictedClass = (case.classification as? Classification.Conclusive)?.lesion?.name,
            scoreMalignant = case.classification.scores[LesionClass.MALIGNANT],
            scoreBenign = case.classification.scores[LesionClass.BENIGN],
            scoreNonNeoplastic = case.classification.scores[LesionClass.NON_NEOPLASTIC],
            modelVersion = case.modelVersion,
            createdAt = case.createdAt,
            ownerUserId = ownerUserId,
        )
    }
}
