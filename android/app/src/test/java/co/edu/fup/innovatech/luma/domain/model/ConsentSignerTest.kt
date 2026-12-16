package co.edu.fup.innovatech.luma.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConsentSignerTest {
    @Test
    fun minorAgeUsesEighteenYearsInAnyUnit() {
        assertTrue(isMinorAge(17, EvolutionUnit.YEARS))
        assertFalse(isMinorAge(18, EvolutionUnit.YEARS))
        assertTrue(isMinorAge(8, EvolutionUnit.MONTHS))
        assertTrue(isMinorAge(215, EvolutionUnit.MONTHS))
        assertFalse(isMinorAge(219, EvolutionUnit.MONTHS))
        assertTrue(isMinorAge(0, EvolutionUnit.DAYS))
    }

    @Test
    fun minorMustBeAuthorizedByLegalRepresentative() {
        assertNotNull(consentSignerMismatch(ConsentSigner.PATIENT, 10, EvolutionUnit.YEARS))
        assertNull(consentSignerMismatch(ConsentSigner.LEGAL_REPRESENTATIVE, 10, EvolutionUnit.YEARS))
        assertNull(consentSignerMismatch(ConsentSigner.LEGAL_REPRESENTATIVE, 6, EvolutionUnit.MONTHS))
    }

    @Test
    fun adultAuthorizesThemselves() {
        assertNull(consentSignerMismatch(ConsentSigner.PATIENT, 40, EvolutionUnit.YEARS))
        assertNotNull(consentSignerMismatch(ConsentSigner.LEGAL_REPRESENTATIVE, 40, EvolutionUnit.YEARS))
    }

    @Test
    fun consentTextVersionIncludesTrainingConsent() {
        assertEquals("v5", CaseIntake.CONSENT_TEXT_VERSION)
    }
}
