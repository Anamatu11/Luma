package co.edu.fup.innovatech.luma.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CaseIntakeTest {
    private fun intake(
        approxAge: Int = 40,
        approxAgeUnit: EvolutionUnit = EvolutionUnit.YEARS,
        consentAnalysis: Boolean = true,
        consentMethod: ConsentMethod = ConsentMethod.VERBAL_WITH_WITNESS,
        witnessName: String? = "Testigo",
        signatureEvidencePath: String? = null,
        evolution: Evolution = Evolution.UNKNOWN,
        evolutionAmount: Int? = null,
        evolutionUnit: EvolutionUnit? = null,
    ) = CaseIntake(
        id = "b5a2a176-8c81-4ae3-817a-daf1664a456d",
        healthFacility = "Centro de salud",
        bodyZone = BodyZone.TRUNK,
        evolution = evolution,
        approxAge = approxAge,
        approxAgeUnit = approxAgeUnit,
        sex = Sex.UNDISCLOSED,
        consentAnalysis = consentAnalysis,
        consentResearch = false,
        consentSigner = if (isMinorAge(approxAge, approxAgeUnit)) {
            ConsentSigner.LEGAL_REPRESENTATIVE
        } else {
            ConsentSigner.SELF
        },
        consentMethod = consentMethod,
        witnessName = witnessName,
        signatureEvidencePath = signatureEvidencePath,
        consentRecordedAt = 1,
        evolutionAmount = evolutionAmount,
        evolutionUnit = evolutionUnit,
    )

    @Test
    fun acceptsTheConsentEvidenceMethodsFromTheApiContract() {
        assertEquals(ConsentMethod.VERBAL_WITH_WITNESS, intake().consentMethod)
        assertEquals(
            ConsentMethod.SIGNATURE,
            intake(
                consentMethod = ConsentMethod.SIGNATURE,
                witnessName = null,
                signatureEvidencePath = "cases/signature.enc",
            ).consentMethod,
        )
    }

    @Test
    fun requiresAnalysisAuthorizationAndValidApproximateAge() {
        assertThrows(IllegalArgumentException::class.java) {
            intake(consentAnalysis = false)
        }
        listOf(-1, 111).forEach { age ->
            assertThrows(IllegalArgumentException::class.java) { intake(approxAge = age) }
        }
    }

    @Test
    fun validatesApproximateAgeAgainstItsSelectedUnit() {
        assertEquals(3, intake(approxAge = 3, approxAgeUnit = EvolutionUnit.MONTHS).approxAge)
        assertEquals(2, intake(approxAge = 2, approxAgeUnit = EvolutionUnit.WEEKS).approxAge)
        assertThrows(IllegalArgumentException::class.java) {
            intake(approxAge = 1321, approxAgeUnit = EvolutionUnit.MONTHS)
        }
        assertThrows(IllegalArgumentException::class.java) {
            intake(approxAge = 40_151, approxAgeUnit = EvolutionUnit.DAYS)
        }
    }

    @Test
    fun requiresEvidenceForTheSelectedConsentMethod() {
        assertThrows(IllegalArgumentException::class.java) {
            intake(consentMethod = ConsentMethod.VERBAL_WITH_WITNESS, witnessName = " ")
        }
        assertThrows(IllegalArgumentException::class.java) {
            intake(consentMethod = ConsentMethod.SIGNATURE, witnessName = null)
        }
    }

    @Test
    fun derivesEvolutionCategoryFromExactDuration() {
        assertEquals(Evolution.UNDER_1_MONTH, evolutionForDuration(29, EvolutionUnit.DAYS))
        assertEquals(Evolution.FROM_1_TO_6_MONTHS, evolutionForDuration(1, EvolutionUnit.MONTHS))
        assertEquals(Evolution.FROM_1_TO_6_MONTHS, evolutionForDuration(6, EvolutionUnit.MONTHS))
        assertEquals(Evolution.OVER_6_MONTHS, evolutionForDuration(7, EvolutionUnit.MONTHS))
    }

    @Test
    fun rejectsInvalidOrInconsistentExactEvolutionDuration() {
        assertThrows(IllegalArgumentException::class.java) {
            evolutionForDuration(0, EvolutionUnit.DAYS)
        }
        assertThrows(IllegalArgumentException::class.java) {
            intake(
                evolution = Evolution.UNKNOWN,
                evolutionAmount = 2,
                evolutionUnit = EvolutionUnit.MONTHS,
            )
        }
    }

    @Test
    fun currentConsentTextRequiresWhoSignedAndMatchesAge() {
        val adult = intake(approxAge = 40)
        assertThrows(IllegalArgumentException::class.java) { adult.copy(consentSigner = null) }
        assertThrows(IllegalArgumentException::class.java) {
            adult.copy(consentSigner = ConsentSigner.LEGAL_REPRESENTATIVE)
        }
        val child = intake(approxAge = 6, approxAgeUnit = EvolutionUnit.YEARS)
        assertEquals(ConsentSigner.LEGAL_REPRESENTATIVE, child.consentSigner)
        assertThrows(IllegalArgumentException::class.java) {
            child.copy(consentSigner = ConsentSigner.SELF)
        }
    }

    @Test
    fun legacyConsentTextMayOmitWhoSigned() {
        val legacy = intake().copy(consentTextVersion = "v4", consentSigner = null)
        assertEquals(null, legacy.consentSigner)
    }
}
