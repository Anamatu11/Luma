package co.edu.fup.innovatech.luma.ui.capture

import androidx.camera.core.ImageProxy
import kotlin.math.abs
import kotlin.math.max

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
        val limit = buffer.limit()
        return measure(image.width, image.height) { x, y ->
            val index = y * plane.rowStride + x * plane.pixelStride
            if (index in 0 until limit) buffer.get(index).toInt() and 0xff else null
        }
    }

    /**
     * Luz media y nitidez del centro de la imagen (donde va la lesión). La nitidez es la media
     * del 2 % de diferencias más fuertes entre píxeles vecinos: un desenfoque suaviza justo
     * esos bordes finos, aunque la piel sea lisa y tenga poco contraste.
     */
    fun measure(width: Int, height: Int, luminanceAt: (Int, Int) -> Int?): CaptureQuality {
        val left = width / 4
        val right = width - left
        val top = height / 4
        val bottom = height - top
        val xStep = ((right - left) / GRID).coerceAtLeast(1)
        val yStep = ((bottom - top) / GRID).coerceAtLeast(1)
        var luminanceTotal = 0L
        var luminanceSamples = 0
        val gradients = ArrayList<Int>(GRID * GRID)

        for (y in (top + 1) until (bottom - 1) step yStep) {
            for (x in (left + 1) until (right - 1) step xStep) {
                val center = luminanceAt(x, y) ?: continue
                luminanceTotal += center
                luminanceSamples++
                val east = luminanceAt(x + 1, y) ?: continue
                val west = luminanceAt(x - 1, y) ?: continue
                val south = luminanceAt(x, y + 1) ?: continue
                val north = luminanceAt(x, y - 1) ?: continue
                gradients += abs(east - west) + abs(south - north)
            }
        }

        val meanLuminance = if (luminanceSamples == 0) Float.NaN
        else luminanceTotal.toFloat() / luminanceSamples
        val sharpness = if (gradients.isEmpty()) {
            Float.NaN
        } else {
            gradients.sortDescending()
            val strongest = gradients.subList(0, (gradients.size / STRONGEST_EDGES_DIVISOR).coerceAtLeast(1))
            strongest.sum().toFloat() / strongest.size
        }
        return assess(meanLuminance, sharpness)
    }

    private const val GRID = 80

    /** Se promedia el 2 % de bordes más fuertes: los de la lesión, no la textura de la piel. */
    private const val STRONGEST_EDGES_DIVISOR = 50
    private const val MIN_LUMINANCE = 45f
    private const val MAX_LUMINANCE = 215f

    /** Por debajo de esto la imagen está claramente borrosa, sea cual sea la escena. */
    const val MIN_SHARPNESS = 6f
}

/**
 * Decide si la imagen está enfocada comparándola con la mejor nitidez reciente de la misma
 * escena (la piel lisa nunca llega a valores altos) y con la confirmación de la cámara tras
 * tocar la pantalla. Se usa desde el hilo de análisis y el principal, por eso es sincronizado.
 */
class FocusTracker {
    private var peak = 0f
    private var cameraFocusedUntilMillis = 0L

    @Synchronized
    fun onCameraFocusResult(success: Boolean, nowMillis: Long) {
        cameraFocusedUntilMillis = if (success) nowMillis + CAMERA_FOCUS_VALID_MILLIS else 0L
    }

    @Synchronized
    fun isInFocus(sharpness: Float, nowMillis: Long): Boolean {
        if (!sharpness.isFinite() || sharpness < CaptureQualityAnalyzer.MIN_SHARPNESS) {
            peak *= PEAK_DECAY
            return false
        }
        peak = max(peak * PEAK_DECAY, sharpness)
        val cameraConfirmed = nowMillis < cameraFocusedUntilMillis
        val ratio = if (cameraConfirmed) CONFIRMED_RATIO else RELATIVE_RATIO
        return sharpness >= peak * ratio
    }

    private companion object {
        /** La nitidez máxima recordada se olvida poco a poco (unos segundos). */
        const val PEAK_DECAY = 0.99f
        const val RELATIVE_RATIO = 0.7f
        const val CONFIRMED_RATIO = 0.45f
        const val CAMERA_FOCUS_VALID_MILLIS = 4_000L
    }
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
