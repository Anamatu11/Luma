package co.edu.fup.innovatech.luma.ui.panel

import co.edu.fup.innovatech.luma.testing.AppStrings
import co.edu.fup.innovatech.luma.ml.InvalidModelCardException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class EquityCardTest {
    @Test
    fun bundledEquityCardHasTheThreeFitzpatrickGroups() {
        val card = EquityCard.parse(File("src/main/assets/equity_card.json").readText(Charsets.UTF_8))

        assertTrue(card.isApproved)
        assertEquals(listOf("I-II", "III-IV", "V-VI"), card.groups.map { it.group })
        card.groups.forEach { group ->
            assertTrue(group.ciLow <= group.sensitivity && group.sensitivity <= group.ciHigh)
            assertEquals(group.malignant, group.detected + group.falseNegatives)
        }
        assertEquals(0.75f, card.minGroupSensitivity, 0f)
        assertEquals(0.10f, card.maxSensitivityGap, 1e-6f)
    }

    @Test
    fun plainLanguageHelpers() {
        assertEquals(94, perHundred(0.9375f))
        assertEquals(85, perHundred(0.8519f))
        assertEquals("Piel oscura", AppStrings.spanish.get(skinToneRes("V-VI")!!))
        assertEquals("Dark skin", AppStrings.english.get(skinToneRes("V-VI")!!))
        assertEquals("oscura", AppStrings.spanish.get(skinToneShortRes("V-VI")!!))
        assertEquals(co.edu.fup.innovatech.luma.domain.model.FitzpatrickGroup.III_IV, fitzpatrickGroup("III-IV"))
    }

    @Test
    fun flagsWhenTheGapIntervalExceedsTheMaximum() {
        val card = EquityCard.parse(cardJson(gapCiHigh = 0.16))

        assertTrue(card.gapUpperBoundExceedsMax)
    }

    @Test
    fun rejectsIntervalThatDoesNotContainTheSensitivity() {
        assertThrows(InvalidModelCardException::class.java) {
            EquityCard.parse(cardJson(ciLow = 0.95))
        }
    }

    private fun cardJson(gapCiHigh: Double = 0.08, ciLow: Double = 0.85) = """
        {
          "model": "Modelo de prueba", "date": "2026-12-15",
          "thresholds": { "max_sensitivity_gap": 0.1, "min_group_sensitivity": 0.75,
                          "min_malignant_cases_per_group": 100, "groups": ["I-II"] },
          "gate": { "status": "publishable", "gap": 0.05, "gap_ci": [0.01, $gapCiHigh],
                    "reason": "Cumple" },
          "groups": { "I-II": { "n_images": 300, "n_malignant": 120, "detected": 108,
                                "false_negatives": 12, "sensitivity": 0.9, "ci_low": $ciLow,
                                "ci_high": 0.94, "specificity": 0.7, "inconclusive_rate": 0.05 } }
        }
    """.trimIndent()
}
