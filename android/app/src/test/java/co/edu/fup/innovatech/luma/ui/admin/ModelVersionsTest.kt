package co.edu.fup.innovatech.luma.ui.admin

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ModelVersionsTest {
    private fun asset(name: String) = File("src/main/assets/$name").readText(Charsets.UTF_8)

    @Test
    fun installedModelsAreReadFromTheirCards() {
        val classifier = parseInstalledModel("Clasificador de lesiones", asset("model_card.json"))
        val detector = parseInstalledModel("Detector de piel", asset("skin_detector_card.json"))

        assertTrue(classifier.approved)
        assertEquals(listOf("Maligno", "Benigno", "No neoplásico"), classifier.outputs)
        assertTrue(detector.approved)
        assertEquals(listOf("Piel", "No piel"), detector.outputs)
    }

    @Test
    fun historyMarksTheApprovedModelInUseAndIsNewestFirst() {
        val parsed = parseModelHistory(asset("model_history.json"))
        val history = parsed.versions
        assertTrue(parsed.note!!.isNotBlank())

        assertEquals(4, history.size)
        assertEquals(history.sortedByDescending { it.date }, history)
        val inUse = history.single { it.inUse }
        assertTrue(inUse.approved)
        assertEquals(parseInstalledModel("x", asset("model_card.json")).name, inUse.name)
        assertFalse(history.filterNot { it.inUse }.any { it.approved })
        history.forEach {
            assertEquals(setOf("I-II", "III-IV", "V-VI"), it.sensitivity.keys)
            assertTrue(it.evaluation.isNotBlank())
        }
        assertEquals(listOf("Modelo A v0.1"), history.filterNot { it.comparable }.map { it.name })
    }

    @Test
    fun datesFollowTheAppLanguage() {
        assertEquals("14 dic 2026", dateLabel("2026-12-14", Locale.forLanguageTag("es-CO")))
        assertEquals("14 Dec 2026", dateLabel("2026-12-14", Locale.forLanguageTag("en-US")))
        assertEquals("sin fecha", dateLabel("sin fecha"))
    }
}
