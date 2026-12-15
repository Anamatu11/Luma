package co.edu.fup.innovatech.luma.ml

import co.edu.fup.innovatech.luma.domain.model.LesionClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ModelCardTest {
    @Test
    fun bundledModelCardMeetsTheAppContract() {
        val card = ModelCard.parse(File("src/main/assets/model_card.json").readText(Charsets.UTF_8))

        assertTrue("El modelo empaquetado debe estar aprobado por la Compuerta", card.isApproved)
        assertEquals(224, card.inputSize)
        assertEquals(
            listOf(LesionClass.MALIGNANT, LesionClass.BENIGN, LesionClass.NON_NEOPLASTIC),
            card.classOrder,
        )
        assertTrue(card.tau in 0f..1f)
        assertTrue(card.malignantThreshold in 0f..1f)
        assertTrue(card.modelVersion.isNotBlank())
    }

    @Test
    fun parsesValuesFromTheCard() {
        val card = ModelCard.parse(cardJson())

        assertEquals("Modelo de prueba v1", card.modelVersion)
        assertEquals(0.9f, card.tau, 0f)
        assertEquals(0.01f, card.malignantThreshold, 0f)
        assertTrue(card.isApproved)
    }

    @Test
    fun blockedGateIsNotApproved() {
        assertFalse(ModelCard.parse(cardJson(gate = "blocked")).isApproved)
    }

    @Test
    fun rejectsCardWithoutMalignantThreshold() {
        val json = cardJson().replace("\"threshold\": 0.01,", "")

        assertThrows(InvalidModelCardException::class.java) { ModelCard.parse(json) }
    }

    @Test
    fun rejectsUnknownOutputClass() {
        val json = cardJson(output = "\"Maligno\", \"Benigno\", \"Otro\"")

        assertThrows(InvalidModelCardException::class.java) { ModelCard.parse(json) }
    }

    @Test
    fun rejectsInputThatIsNotNhwcRgb() {
        val json = cardJson().replace("\"NHWC\"", "\"NCHW\"")

        assertThrows(InvalidModelCardException::class.java) { ModelCard.parse(json) }
    }

    @Test
    fun rejectsMalformedJson() {
        assertThrows(InvalidModelCardException::class.java) { ModelCard.parse("{no es json") }
    }

    private fun cardJson(
        gate: String = "publishable",
        output: String = "\"Maligno\", \"Benigno\", \"No neoplásico\"",
    ) = """
        {
          "model": "Modelo de prueba v1",
          "tau": 0.9,
          "threshold": 0.01,
          "gate": { "status": "$gate" },
          "input": { "shape": [1, 224, 224, 3], "layout": "NHWC", "range": "RGB 0..1" },
          "output": [$output]
        }
    """.trimIndent()
}
