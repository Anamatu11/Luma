package co.edu.fup.innovatech.luma.data.remote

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
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CaseUploadApiTest {
    private val scores = ClassScores(
        mapOf(
            LesionClass.MALIGNANT to 0.4f,
            LesionClass.BENIGN to 0.35f,
            LesionClass.NON_NEOPLASTIC to 0.25f,
        ),
    )

    @Test
    fun caseJsonMatchesTheApiContract() {
        val json = JsonParser.parseString(caseUploadJson(case(Classification.Conclusive(LesionClass.BENIGN, scores))))
            .asJsonObject

        assertEquals(
            setOf(
                "id", "health_facility", "health_facility_code", "body_zone", "evolution",
                "evolution_amount", "evolution_unit", "approx_age", "approx_age_unit", "sex",
                "consent_analysis", "consent_research", "consent_method", "consent_signer", "witness_name",
                "consent_text_version", "consent_recorded_at", "predicted_class",
                "score_malignant", "score_benign", "score_non_neoplastic", "model_version",
                "captured_at",
            ),
            json.keySet(),
        )
        assertEquals("b5a2a176-8c81-4ae3-817a-daf1664a456d", json["id"].asString)
        assertEquals("LEFT_ARM", json["body_zone"].asString)
        assertEquals("MONTHS", json["evolution_unit"].asString)
        assertEquals("VERBAL_WITH_WITNESS", json["consent_method"].asString)
        assertEquals("SELF", json["consent_signer"].asString)
        assertEquals("BENIGN", json["predicted_class"].asString)
        assertEquals(0.4f, json["score_malignant"].asFloat, 0f)
        assertEquals("2025-12-04T00:00:00Z", json["consent_recorded_at"].asString)
        assertEquals("2025-12-04T00:01:40Z", json["captured_at"].asString)
    }

    @Test
    fun inconclusiveCaseSendsExplicitNullPredictedClass() {
        val json = JsonParser.parseString(caseUploadJson(case(Classification.Inconclusive(scores))))
            .asJsonObject

        assertTrue(json.has("predicted_class"))
        assertTrue(json["predicted_class"].isJsonNull)
    }

    @Test
    fun caseJsonDoesNotIncludePatientName() {
        val json = caseUploadJson(case(Classification.Inconclusive(scores)))

        assertFalse(json.contains("patient", ignoreCase = true))
    }

    @Test
    fun serverResponsesMapToSyncDecisions() {
        assertEquals(UploadOutcome.Accepted, uploadOutcomeFor(201))
        assertEquals(UploadOutcome.Accepted, uploadOutcomeFor(200))
        assertEquals(UploadOutcome.Unauthorized, uploadOutcomeFor(401))
        assertEquals(UploadOutcome.Unauthorized, uploadOutcomeFor(403))
        assertTrue(uploadOutcomeFor(409) is UploadOutcome.Rejected)
        assertTrue(uploadOutcomeFor(422) is UploadOutcome.Rejected)
        assertTrue(uploadOutcomeFor(503) is UploadOutcome.Retry)
        assertTrue(uploadOutcomeFor(429) is UploadOutcome.Retry)
    }

    private fun case(classification: Classification): SkinCase {
        val intake = CaseIntake(
            id = "b5a2a176-8c81-4ae3-817a-daf1664a456d",
            healthFacility = "Centro de salud",
            healthFacilityCode = "198240754713",
            bodyZone = BodyZone.LEFT_ARM,
            evolution = Evolution.FROM_1_TO_6_MONTHS,
            evolutionAmount = 2,
            evolutionUnit = EvolutionUnit.MONTHS,
            approxAge = 58,
            approxAgeUnit = EvolutionUnit.YEARS,
            sex = Sex.FEMALE,
            consentAnalysis = true,
            consentResearch = true,
            consentSigner = ConsentSigner.SELF,
            consentMethod = ConsentMethod.VERBAL_WITH_WITNESS,
            witnessName = "Testigo",
            consentRecordedAt = 1_764_806_400_000,
        )
        return SkinCase(
            id = intake.id,
            imagePath = "cases/${intake.id}.enc",
            intake = intake,
            classification = classification,
            modelVersion = "Modelo A mnv3l_v2_ddi v0.1",
            createdAt = 1_764_806_500_000,
        )
    }
}
