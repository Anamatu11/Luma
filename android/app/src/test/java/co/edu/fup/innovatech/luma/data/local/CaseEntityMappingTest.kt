package co.edu.fup.innovatech.luma.data.local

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
import org.junit.Assert.assertEquals
import org.junit.Test

class CaseEntityMappingTest {
    @Test
    fun queuedCaseRoundTripRetainsConsentMetadataAndAllScores() {
        val intake = CaseIntake(
            id = "b5a2a176-8c81-4ae3-817a-daf1664a456d",
            healthFacility = "Centro de salud",
            healthFacilityCode = "198240754713",
            bodyZone = BodyZone.LEFT_ARM,
            evolution = Evolution.FROM_1_TO_6_MONTHS,
            evolutionAmount = 2,
            evolutionUnit = EvolutionUnit.MONTHS,
            approxAge = 58,
            approxAgeUnit = EvolutionUnit.MONTHS,
            sex = Sex.FEMALE,
            consentAnalysis = true,
            consentResearch = true,
            consentSigner = ConsentSigner.LEGAL_REPRESENTATIVE,
            consentMethod = ConsentMethod.VERBAL_WITH_WITNESS,
            witnessName = "Testigo",
            consentRecordedAt = 1_764_806_400_000,
        )
        val case = SkinCase(
            id = intake.id,
            imagePath = "cases/${intake.id}.enc",
            intake = intake,
            classification = Classification.Inconclusive(
                ClassScores(
                    mapOf(
                        LesionClass.MALIGNANT to 0.4f,
                        LesionClass.BENIGN to 0.35f,
                        LesionClass.NON_NEOPLASTIC to 0.25f,
                    ),
                ),
            ),
            modelVersion = "model-a-0.1",
            createdAt = 1_764_806_500_000,
        )

        assertEquals(case, QueuedCaseEntity.fromDomain(case).toDomain())
    }

    @Test
    fun intakeDraftRoundTripRetainsOptionalResearchConsent() {
        val intake = CaseIntake(
            id = "4c4109fa-b0d7-4e8d-aef4-67f21c342f7b",
            healthFacility = "Puesto de salud",
            bodyZone = BodyZone.HEAD_NECK,
            evolution = Evolution.UNKNOWN,
            approxAge = 31,
            sex = Sex.UNDISCLOSED,
            consentAnalysis = true,
            consentResearch = false,
            consentSigner = ConsentSigner.SELF,
            consentMethod = ConsentMethod.SIGNATURE,
            signatureEvidencePath = "cases/signature.enc",
            consentRecordedAt = 1_764_806_400_000,
        )

        assertEquals(intake, CaseIntakeEntity.fromDomain(intake).toDomain())
    }

    @Test
    fun localDraftStoresNameOutsideTheDomainCase() {
        val intake = CaseIntake(
            id = "4c4109fa-b0d7-4e8d-aef4-67f21c342f7b",
            healthFacility = "Puesto de salud",
            bodyZone = BodyZone.HEAD_NECK,
            evolution = Evolution.UNKNOWN,
            approxAge = 31,
            sex = Sex.UNDISCLOSED,
            consentAnalysis = true,
            consentResearch = false,
            consentSigner = ConsentSigner.SELF,
            consentMethod = ConsentMethod.SIGNATURE,
            signatureEvidencePath = "cases/signature.enc",
            consentRecordedAt = 1_764_806_400_000,
        )

        val draft = CaseIntakeEntity.fromDomain(intake, "Persona de prueba")

        assertEquals("Persona de prueba", draft.patientFullName)
        assertEquals(intake, draft.toDomain())
    }
}
