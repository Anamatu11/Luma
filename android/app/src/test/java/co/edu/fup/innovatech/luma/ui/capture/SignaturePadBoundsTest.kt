package co.edu.fup.innovatech.luma.ui.capture

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SignaturePadBoundsTest {
    @Test
    fun acceptsPointsInsideCanvasAndRejectsOutsideEdges() {
        val size = IntSize(300, 180)

        assertTrue(isInsideSignatureCanvas(Offset.Zero, size))
        assertTrue(isInsideSignatureCanvas(Offset(299.9f, 179.9f), size))
        assertFalse(isInsideSignatureCanvas(Offset(-0.1f, 10f), size))
        assertFalse(isInsideSignatureCanvas(Offset(10f, 180f), size))
        assertFalse(isInsideSignatureCanvas(Offset(300f, 10f), size))
        assertFalse(isInsideSignatureCanvas(Offset(10f, -0.1f), size))
    }

    @Test
    fun rejectsPointsWhenCanvasHasNoSize() {
        assertFalse(isInsideSignatureCanvas(Offset.Zero, IntSize.Zero))
    }
}
