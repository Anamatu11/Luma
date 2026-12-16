package co.edu.fup.innovatech.luma.ui.promoter

import co.edu.fup.innovatech.luma.domain.model.SuggestedAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class MyCaseDetailLabelsTest {
    @Test
    fun timeAmountsUseSpanishSingularAndPlural() {
        assertEquals("1 año", timeAmountLabel(1, "YEARS"))
        assertEquals("58 meses", timeAmountLabel(58, "MONTHS"))
        assertEquals("3 semanas", timeAmountLabel(3, "WEEKS"))
        assertEquals("1 día", timeAmountLabel(1, "DAYS"))
        assertNull(timeAmountLabel(null, "DAYS"))
        assertNull(timeAmountLabel(4, null))
    }

    @Test
    fun sexIsShownInSpanish() {
        assertEquals("Femenino", sexLabel("FEMALE"))
        assertEquals("No informado", sexLabel("UNDISCLOSED"))
        assertNull(sexLabel(null))
    }

    @Test
    fun promoterGuidanceNeverPrescribesOrRefers() {
        SuggestedAction.entries.forEach { action ->
            val text = action.promoterGuidance().lowercase()
            assertFalse(text.contains("remit"))
            assertFalse(text.contains("diagnóstico"))
            assertFalse(text.contains("dermatólogo"))
        }
    }
}
