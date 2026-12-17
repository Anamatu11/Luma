package co.edu.fup.innovatech.luma.ui.promoter

import co.edu.fup.innovatech.luma.R
import co.edu.fup.innovatech.luma.domain.model.SuggestedAction
import co.edu.fup.innovatech.luma.testing.AppStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class MyCaseDetailLabelsTest {
    private val es = AppStrings.spanish
    private val en = AppStrings.english

    private fun time(strings: AppStrings, amount: Int, unit: String) =
        strings.quantity(timeUnitPluralRes(unit)!!, amount, amount)

    @Test
    fun timeAmountsUseSingularAndPlural() {
        assertEquals("1 año", time(es, 1, "YEARS"))
        assertEquals("58 meses", time(es, 58, "MONTHS"))
        assertEquals("3 semanas", time(es, 3, "WEEKS"))
        assertEquals("1 día", time(es, 1, "DAYS"))
        assertEquals("1 year", time(en, 1, "YEARS"))
        assertEquals("58 months", time(en, 58, "MONTHS"))
        assertNull(timeUnitPluralRes("DECADES"))
    }

    @Test
    fun sexInSpanishAndEnglish() {
        assertEquals("Femenino", es.get(sexRes("FEMALE")!!))
        assertEquals("No informado", es.get(sexRes("UNDISCLOSED")!!))
        assertEquals("Female", en.get(sexRes("FEMALE")!!))
        assertNull(sexRes("OTHER"))
    }

    @Test
    fun promoterGuidanceNeverPrescribesOrRefers() {
        SuggestedAction.entries.forEach { action ->
            val spanish = es.get(action.promoterGuidanceRes()).lowercase()
            assertFalse(spanish.contains("remit"))
            assertFalse(spanish.contains("diagnóstico"))
            assertFalse(spanish.contains("dermatólogo"))
            val english = en.get(action.promoterGuidanceRes()).lowercase()
            assertFalse(english.contains("refer"))
            assertFalse(english.contains("diagnos"))
            assertFalse(english.contains("dermatologist"))
        }
    }

    @Test
    fun reviewDisclaimerIsTranslated() {
        assertEquals(
            "This is not a diagnosis or a referral. The general practitioner assesses the person " +
                "and, if needed, refers them through their health insurer (EPS).",
            en.get(R.string.case_detail_not_diagnosis),
        )
    }
}
