package co.edu.fup.innovatech.luma.ui.promoter

import co.edu.fup.innovatech.luma.R
import co.edu.fup.innovatech.luma.data.remote.PromoterCaseStatus
import co.edu.fup.innovatech.luma.testing.AppStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId

class MyCasesLabelsTest {
    private val bogota = ZoneId.of("America/Bogota")
    private val es = AppStrings.spanish
    private val en = AppStrings.english

    @Test
    fun apiUtcTimeIsShownInLocalTime() {
        assertEquals("15/12/2026 17:37", localDateTimeLabel("2026-12-15T22:37:59.395322Z", bogota))
        assertEquals("15/12/2026 17:37", localDateTimeLabel("2026-12-15T22:37:59+00:00", bogota))
    }

    @Test
    fun unparseableTimeFallsBackToRawText() {
        assertEquals("sin fecha", localDateTimeLabel("sin fecha", bogota))
    }

    @Test
    fun labelsInSpanishAndEnglish() {
        assertEquals("Brazo derecho", es.get(bodyZoneRes("RIGHT_ARM")!!))
        assertEquals("Right arm", en.get(bodyZoneRes("RIGHT_ARM")!!))
        assertEquals("No neoplásico", es.get(predictedClassRes("NON_NEOPLASTIC")!!))
        assertEquals("No concluyente", es.get(predictedClassRes(null)!!))
        assertEquals("Inconclusive", en.get(predictedClassRes(null)!!))
        assertEquals("Validado por dermatólogo", es.get(PromoterCaseStatus.REVIEWED.labelRes()))
        assertEquals("Validated by dermatologist", en.get(PromoterCaseStatus.REVIEWED.labelRes()))
    }

    @Test
    fun unknownApiValuesHaveNoTranslation() {
        assertNull(bodyZoneRes("ELBOW"))
        assertNull(predictedClassRes("OTHER"))
    }

    @Test
    fun caseCountUsesSingularAndPlural() {
        assertEquals("Mostrando el caso más reciente", es.quantity(R.plurals.my_cases_showing, 1, 1))
        assertEquals("Mostrando los 4 casos más recientes", es.quantity(R.plurals.my_cases_showing, 4, 4))
        assertEquals("Showing the 4 most recent cases", en.quantity(R.plurals.my_cases_showing, 4, 4))
    }
}
