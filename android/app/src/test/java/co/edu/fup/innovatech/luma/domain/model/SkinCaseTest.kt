package co.edu.fup.innovatech.luma.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SkinCaseTest {
    private val scores = ClassScores(
        mapOf(
            LesionClass.MALIGNANT to 0.2f,
            LesionClass.BENIGN to 0.7f,
            LesionClass.NON_NEOPLASTIC to 0.1f,
        ),
    )

    private fun case(
        id: String = SkinCase.newId(),
        imagePath: String = "cases/foto.enc",
        modelVersion: String = "model-a-0.1",
        createdAt: Long = 1_764_806_400_000,
        consentAnalysis: Boolean = true,
    ) = SkinCase(
        id = id,
        imagePath = imagePath,
        intake = CaseIntake(
            id = id,
            healthFacility = "Centro de salud",
            bodyZone = BodyZone.TRUNK,
            evolution = Evolution.UNKNOWN,
            approxAge = 45,
            sex = Sex.UNDISCLOSED,
            consentAnalysis = consentAnalysis,
            consentResearch = false,
            consentSigner = ConsentSigner.SELF,
            consentMethod = ConsentMethod.VERBAL_WITH_WITNESS,
            witnessName = "Testigo",
            consentRecordedAt = createdAt,
        ),
        classification = Classification.Inconclusive(scores),
        modelVersion = modelVersion,
        createdAt = createdAt,
    )

    @Test
    fun validCaseKeepsItsClassificationScores() {
        assertEquals(0.7f, case().classification.scores[LesionClass.BENIGN])
    }

    @Test
    fun newIdIsAUniqueUuid() {
        val id = SkinCase.newId()
        assertEquals(36, id.length)
        assertNotEquals(id, SkinCase.newId())
    }

    @Test
    fun rejectsIdsThatAreNotCanonicalUuids() {
        listOf("", "caso-1", "1-1-1-1-1", SkinCase.newId().uppercase()).forEach { invalid ->
            assertThrows(IllegalArgumentException::class.java) { case(id = invalid) }
        }
    }

    @Test
    fun rejectsCaseWithoutConsent() {
        assertThrows(IllegalArgumentException::class.java) { case(consentAnalysis = false) }
    }

    @Test
    fun rejectsMissingImageModelVersionOrDate() {
        assertThrows(IllegalArgumentException::class.java) { case(imagePath = " ") }
        assertThrows(IllegalArgumentException::class.java) { case(modelVersion = "") }
        assertThrows(IllegalArgumentException::class.java) { case(createdAt = 0) }
    }
}
