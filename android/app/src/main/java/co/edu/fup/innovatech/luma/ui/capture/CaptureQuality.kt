package co.edu.fup.innovatech.luma.ui.capture

import androidx.camera.core.ImageProxy
import kotlin.math.abs

data class CaptureQuality(
    val isWellLit: Boolean,
    val isInFocus: Boolean,
    val meanLuminance: Float,
    val sharpness: Float,
)

object CaptureQualityAnalyzer {
    fun assess(meanLuminance: Float, sharpness: Float): CaptureQuality =
        CaptureQuality(
            isWellLit = meanLuminance.isFinite() && meanLuminance in MIN_LUMINANCE..MAX_LUMINANCE,
            isInFocus = sharpness.isFinite() && sharpness >= MIN_SHARPNESS,
            meanLuminance = meanLuminance,
            sharpness = sharpness,
        )

    fun analyze(image: ImageProxy): CaptureQuality {
        val plane = image.planes.firstOrNull() ?: return assess(Float.NaN, Float.NaN)
        val buffer = plane.buffer.duplicate().apply { position(0) }
        val xStep = (image.width / SAMPLE_COUNT).coerceAtLeast(1)
        val yStep = (image.height / SAMPLE_COUNT).coerceAtLeast(1)
        val left = image.width / 4
        val right = image.width - left
        val top = image.height / 4
        val bottom = image.height - top
        var luminanceTotal = 0L
        var luminanceSamples = 0
        var edgeTotal = 0L
        var edgeSamples = 0

        fun luminanceAt(x: Int, y: Int): Int? {
            val index = y * plane.rowStride + x * plane.pixelStride
            if (index !in 0 until buffer.limit()) return null
            return buffer.get(index).toInt() and 0xff
        }

        for (y in top until bottom step yStep) {
            for (x in left until right step xStep) {
                val value = luminanceAt(x, y) ?: continue
                luminanceTotal += value
                luminanceSamples++

                val horizontal = if (x + xStep < right) luminanceAt(x + xStep, y) else null
                val vertical = if (y + yStep < bottom) luminanceAt(x, y + yStep) else null
                if (horizontal != null) {
                    edgeTotal += abs(value - horizontal)
                    edgeSamples++
                }
                if (vertical != null) {
                    edgeTotal += abs(value - vertical)
                    edgeSamples++
                }
            }
        }

        val meanLuminance = if (luminanceSamples == 0) Float.NaN
        else luminanceTotal.toFloat() / luminanceSamples
        val sharpness = if (edgeSamples == 0) Float.NaN
        else edgeTotal.toFloat() / edgeSamples
        return assess(meanLuminance, sharpness)
    }

    private const val SAMPLE_COUNT = 64
    private const val MIN_LUMINANCE = 45f
    private const val MAX_LUMINANCE = 215f
    private const val MIN_SHARPNESS = 6f
}

/**
 * Qué falta corregir antes de tomar la foto, o null si la imagen tiene buena luz y enfoque.
 * La foto solo se permite con las dos condiciones, para que el análisis sea confiable.
 */
fun captureBlocker(quality: CaptureQuality?): String? = when {
    quality == null -> "Evaluando luz y enfoque…"
    !quality.isWellLit && !quality.isInFocus ->
        "Busca mejor luz y mantén el teléfono quieto hasta que la lesión se vea nítida."
    !quality.isWellLit -> "Ajusta la luz: evita sombras fuertes y reflejos."
    !quality.isInFocus -> "Mantén el teléfono quieto hasta que la lesión se vea nítida."
    else -> null
}
