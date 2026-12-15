package co.edu.fup.innovatech.luma.ml

import co.edu.fup.innovatech.luma.domain.model.Classification
import co.edu.fup.innovatech.luma.domain.model.LesionClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreeningDecisionTest {
    private val card = ModelCard(
        modelVersion = "Modelo de prueba v1",
        tau = 0.9f,
        malignantThreshold = 0.01f,
        gateStatus = ModelCard.APPROVED_GATE_STATUS,
        inputSize = 224,
        classOrder = listOf(LesionClass.MALIGNANT, LesionClass.BENIGN, LesionClass.NON_NEOPLASTIC),
    )

    @Test
    fun malignantAtOrAboveThresholdIsAnAlertEvenWithLowConfidence() {
        val result = decideScreening(floatArrayOf(0.01f, 0.5f, 0.49f), card)

        assertEquals(LesionClass.MALIGNANT, (result as Classification.Conclusive).lesion)
    }

    @Test
    fun belowThresholdAndConfidentReturnsTopClass() {
        val result = decideScreening(floatArrayOf(0.001f, 0.004f, 0.995f), card)

        assertEquals(LesionClass.NON_NEOPLASTIC, (result as Classification.Conclusive).lesion)
    }

    @Test
    fun belowThresholdAndBelowTauIsInconclusiveAndKeepsScores() {
        val result = decideScreening(floatArrayOf(0.005f, 0.6f, 0.395f), card)

        assertTrue(result is Classification.Inconclusive)
        assertEquals(0.6f, result.scores[LesionClass.BENIGN], 0f)
    }

    @Test
    fun usesTheClassOrderFromTheCard() {
        val reordered = card.copy(
            classOrder = listOf(LesionClass.BENIGN, LesionClass.NON_NEOPLASTIC, LesionClass.MALIGNANT),
        )

        val result = decideScreening(floatArrayOf(0.95f, 0.045f, 0.005f), reordered)

        assertEquals(LesionClass.BENIGN, (result as Classification.Conclusive).lesion)
        assertEquals(0.005f, result.scores[LesionClass.MALIGNANT], 0f)
    }

    @Test
    fun rejectsWrongNumberOfOutputs() {
        assertThrows(IllegalArgumentException::class.java) {
            decideScreening(floatArrayOf(0.5f, 0.5f), card)
        }
    }

    @Test
    fun rejectsValuesThatAreNotProbabilities() {
        assertThrows(IllegalArgumentException::class.java) {
            decideScreening(floatArrayOf(2.3f, -1f, 0.1f), card)
        }
    }
}
