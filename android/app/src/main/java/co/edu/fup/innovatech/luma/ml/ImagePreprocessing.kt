package co.edu.fup.innovatech.luma.ml

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import java.io.ByteArrayInputStream
import java.io.IOException

/**
 * Convierte píxeles ARGB (fila por fila) al tensor NHWC que espera el modelo: RGB en 0..1.
 * La normalización con las estadísticas de entrenamiento va dentro del modelo.
 */
fun argbToNhwcRgb(pixels: IntArray, size: Int): FloatArray {
    require(size > 0 && pixels.size == size * size) {
        "Se esperaban ${size * size} píxeles para una imagen de ${size}x$size"
    }
    val tensor = FloatArray(pixels.size * 3)
    pixels.forEachIndexed { index, color ->
        val offset = index * 3
        tensor[offset] = ((color shr 16) and 0xff) / 255f
        tensor[offset + 1] = ((color shr 8) and 0xff) / 255f
        tensor[offset + 2] = (color and 0xff) / 255f
    }
    return tensor
}

/** Decodifica la foto JPEG, la endereza, toma el cuadrado central y la lleva a [size]x[size]. */
fun jpegToModelInput(jpeg: ByteArray, size: Int): FloatArray {
    val decoded = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size)
        ?: throw IOException("No se pudo leer la fotografía")
    val upright = applyExifOrientation(decoded, jpeg)
    val side = minOf(upright.width, upright.height)
    val square = Bitmap.createBitmap(
        upright,
        (upright.width - side) / 2,
        (upright.height - side) / 2,
        side,
        side,
    )
    val scaled = Bitmap.createScaledBitmap(square, size, size, true)
    val pixels = IntArray(size * size)
    scaled.getPixels(pixels, 0, size, 0, 0, size, size)
    listOf(decoded, upright, square, scaled).distinct().forEach(Bitmap::recycle)
    return argbToNhwcRgb(pixels, size)
}

private fun applyExifOrientation(bitmap: Bitmap, jpeg: ByteArray): Bitmap {
    val orientation = ExifInterface(ByteArrayInputStream(jpeg)).getAttributeInt(
        ExifInterface.TAG_ORIENTATION,
        ExifInterface.ORIENTATION_NORMAL,
    )
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matrix.postRotate(90f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matrix.postRotate(270f)
            matrix.postScale(-1f, 1f)
        }
        else -> return bitmap
    }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}
