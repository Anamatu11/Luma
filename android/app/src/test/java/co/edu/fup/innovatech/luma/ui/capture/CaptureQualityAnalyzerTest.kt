package co.edu.fup.innovatech.luma.ui.capture

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureQualityAnalyzerTest {
    @Test
    fun reportsInsufficientLight() {
        val quality = CaptureQualityAnalyzer.assess(meanLuminance = 30f, sharpness = 20f)

        assertFalse(quality.isWellLit)
        assertTrue(quality.isInFocus)
    }

    @Test
    fun reportsInsufficientFocus() {
        val quality = CaptureQualityAnalyzer.assess(meanLuminance = 120f, sharpness = 2f)

        assertTrue(quality.isWellLit)
        assertFalse(quality.isInFocus)
    }

    @Test
    fun acceptsAdequateLightAndFocus() {
        val quality = CaptureQualityAnalyzer.assess(meanLuminance = 120f, sharpness = 12f)

        assertTrue(quality.isWellLit)
        assertTrue(quality.isInFocus)
    }

    @Test
    fun rejectsNonFiniteMeasurements() {
        val quality = CaptureQualityAnalyzer.assess(
            meanLuminance = Float.NaN,
            sharpness = Float.POSITIVE_INFINITY,
        )

        assertFalse(quality.isWellLit)
        assertFalse(quality.isInFocus)
    }

    @Test
    fun photoIsAllowedOnlyWithGoodLightAndFocus() {
        assertNull(captureBlocker(CaptureQualityAnalyzer.assess(meanLuminance = 120f, sharpness = 12f)))
        assertNotNull(captureBlocker(null))
        assertNotNull(captureBlocker(CaptureQualityAnalyzer.assess(meanLuminance = 30f, sharpness = 20f)))
        assertNotNull(captureBlocker(CaptureQualityAnalyzer.assess(meanLuminance = 120f, sharpness = 2f)))
        assertNotNull(captureBlocker(CaptureQualityAnalyzer.assess(meanLuminance = 30f, sharpness = 2f)))
    }
}
