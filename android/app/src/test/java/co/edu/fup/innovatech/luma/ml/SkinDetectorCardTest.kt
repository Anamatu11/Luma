package co.edu.fup.innovatech.luma.ml

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SkinDetectorCardTest {
    @Test
    fun bundledSkinDetectorCardMeetsTheAppContract() {
        val card = SkinDetectorCard.parse(
            File("src/main/assets/skin_detector_card.json").readText(Charsets.UTF_8),
        )

        assertTrue("El detector empaquetado debe estar aprobado por la Compuerta", card.isApproved)
        assertEquals(224, card.inputSize)
        assertEquals(0, card.skinIndex)
        assertTrue(card.skinThreshold in 0f..1f)
    }

    @Test
    fun skinAtOrAboveThresholdIsAccepted() {
        val card = card()

        assertTrue(decideSkin(floatArrayOf(0.4f, 0.6f), card).isSkin)
        assertFalse(decideSkin(floatArrayOf(0.39f, 0.61f), card).isSkin)
    }

    @Test
    fun usesTheOutputOrderFromTheCard() {
        val card = SkinDetectorCard.parse(cardJson(output = "\"No piel\", \"Piel\""))

        val check = decideSkin(floatArrayOf(0.9f, 0.1f), card)

        assertEquals(1, card.skinIndex)
        assertEquals(0.1f, check.skinProbability, 0f)
        assertFalse(check.isSkin)
    }

    @Test
    fun blockedDetectorIsNotApproved() {
        assertFalse(SkinDetectorCard.parse(cardJson(gate = "blocked")).isApproved)
    }

    @Test
    fun rejectsUnknownOutputLabels() {
        assertThrows(InvalidModelCardException::class.java) {
            SkinDetectorCard.parse(cardJson(output = "\"Piel\", \"Otro\""))
        }
    }

    @Test
    fun rejectsValuesThatAreNotProbabilities() {
        assertThrows(IllegalArgumentException::class.java) {
            decideSkin(floatArrayOf(1.5f, -0.5f), card())
        }
    }

    private fun card() = SkinDetectorCard.parse(cardJson())

    private fun cardJson(
        gate: String = "publishable",
        output: String = "\"Piel\", \"No piel\"",
    ) = """
        {
          "model": "Detector de prueba v1",
          "threshold": 0.4,
          "input": { "shape": [1, 224, 224, 3], "layout": "NHWC", "range": "RGB 0..1" },
          "output": [$output],
          "gate": { "status": "$gate" }
        }
    """.trimIndent()
}
