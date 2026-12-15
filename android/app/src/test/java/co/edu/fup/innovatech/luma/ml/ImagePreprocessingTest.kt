package co.edu.fup.innovatech.luma.ml

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ImagePreprocessingTest {
    @Test
    fun convertsArgbPixelsToNhwcRgbBetweenZeroAndOne() {
        val pixels = intArrayOf(
            0xFFFF0000.toInt(), // rojo
            0xFF00FF00.toInt(), // verde
            0xFF0000FF.toInt(), // azul
            0x80336699.toInt(), // el canal alfa se ignora
        )

        val tensor = argbToNhwcRgb(pixels, size = 2)

        assertArrayEquals(
            floatArrayOf(
                1f, 0f, 0f,
                0f, 1f, 0f,
                0f, 0f, 1f,
                0x33 / 255f, 0x66 / 255f, 0x99 / 255f,
            ),
            tensor,
            1e-6f,
        )
    }

    @Test
    fun rejectsPixelCountThatDoesNotMatchSize() {
        assertThrows(IllegalArgumentException::class.java) {
            argbToNhwcRgb(IntArray(3), size = 2)
        }
    }
}
