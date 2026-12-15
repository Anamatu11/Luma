package co.edu.fup.innovatech.luma.ui.promoter

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId

class MyCasesLabelsTest {
    private val bogota = ZoneId.of("America/Bogota")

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
    fun labelsAreInSpanish() {
        assertEquals("Brazo derecho", bodyZoneLabel("RIGHT_ARM"))
        assertEquals("No neoplásico", predictedClassLabel("NON_NEOPLASTIC"))
        assertEquals("No concluyente", predictedClassLabel(null))
    }
}
