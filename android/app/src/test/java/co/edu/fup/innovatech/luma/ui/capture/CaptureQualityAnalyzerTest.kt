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

    /** Piel lisa (gris uniforme con poca textura) con una mancha oscura de bordes nítidos. */
    private fun skinWithLesion(width: Int, height: Int, blurRadius: Int): IntArray {
        val sharp = IntArray(width * height) { i ->
            val x = i % width
            val y = i / width
            val texture = ((x * 7 + y * 13) % 5) - 2 // textura muy leve de la piel
            val dx = x - width / 2
            val dy = y - height / 2
            val inLesion = dx * dx + dy * dy < (width / 10) * (width / 10)
            (if (inLesion) 95 else 150) + texture
        }
        if (blurRadius == 0) return sharp
        // Desenfoque de caja: promedia cada píxel con sus vecinos.
        return IntArray(width * height) { i ->
            val x = i % width
            val y = i / width
            var total = 0
            var count = 0
            for (oy in -blurRadius..blurRadius) for (ox in -blurRadius..blurRadius) {
                val nx = (x + ox).coerceIn(0, width - 1)
                val ny = (y + oy).coerceIn(0, height - 1)
                total += sharp[ny * width + nx]
                count++
            }
            total / count
        }
    }

    private fun measure(pixels: IntArray, width: Int, height: Int) =
        CaptureQualityAnalyzer.measure(width, height) { x, y ->
            if (x in 0 until width && y in 0 until height) pixels[y * width + x] else null
        }

    @Test
    fun sharpLesionOnSmoothSkinCountsAsInFocus() {
        val quality = measure(skinWithLesion(320, 240, blurRadius = 0), 320, 240)
        assertTrue("nitidez=${quality.sharpness}", quality.isInFocus)
        assertTrue(quality.isWellLit)
    }

    @Test
    fun blurredLesionIsMuchLessSharp() {
        val sharp = measure(skinWithLesion(320, 240, blurRadius = 0), 320, 240).sharpness
        val blurred = measure(skinWithLesion(320, 240, blurRadius = 4), 320, 240).sharpness
        assertTrue("nítida=$sharp borrosa=$blurred", blurred < sharp * 0.5f)
    }

    @Test
    fun trackerComparesAgainstTheBestRecentSharpnessOfTheScene() {
        val tracker = FocusTracker()
        assertTrue(tracker.isInFocus(sharpness = 20f, nowMillis = 0))
        // Se movió el teléfono: la nitidez cae a menos de la mitad de lo que ya se logró.
        assertFalse(tracker.isInFocus(sharpness = 9f, nowMillis = 100))
        // Vuelve a enfocar.
        assertTrue(tracker.isInFocus(sharpness = 19f, nowMillis = 200))
    }

    @Test
    fun cameraConfirmationRelaxesTheComparisonForAFewSeconds() {
        val tracker = FocusTracker()
        tracker.isInFocus(sharpness = 20f, nowMillis = 0)
        tracker.onCameraFocusResult(success = true, nowMillis = 1_000)
        assertTrue(tracker.isInFocus(sharpness = 10f, nowMillis = 1_500))
        // Pasado el tiempo de validez vuelve a exigir lo normal.
        assertFalse(tracker.isInFocus(sharpness = 10f, nowMillis = 9_000))
    }

    @Test
    fun clearlyBlurryImageIsNeverInFocus() {
        val tracker = FocusTracker()
        tracker.onCameraFocusResult(success = true, nowMillis = 0)
        assertFalse(tracker.isInFocus(sharpness = 3f, nowMillis = 10))
        assertFalse(tracker.isInFocus(sharpness = Float.NaN, nowMillis = 20))
    }
}
