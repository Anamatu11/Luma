package co.edu.fup.innovatech.luma.i18n

import co.edu.fup.innovatech.luma.ui.admin.parseInstalledModel
import co.edu.fup.innovatech.luma.ui.admin.parseModelHistory
import co.edu.fup.innovatech.luma.ui.i18n.CardTexts
import co.edu.fup.innovatech.luma.ui.panel.EquityCard
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * Los textos que la app muestra de las tarjetas de modelo y del historial deben tener traducción
 * al inglés. Si llega una tarjeta nueva de la canalización, esta prueba indica qué falta traducir.
 */
class CardTextsTest {
    private fun asset(name: String) = File("src/main/assets/$name").readText(Charsets.UTF_8)
    private val english = CardTexts.parse(asset(CardTexts.ASSET))

    @Test
    fun everyDisplayedCardTextHasAnEnglishTranslation() {
        val shown = mutableSetOf<String>()
        listOf("model_card.json", "skin_detector_card.json").forEach { name ->
            val model = parseInstalledModel("", asset(name))
            shown += model.name
            shown += model.gateReason
            shown += model.outputs
        }
        val history = parseModelHistory(asset("model_history.json"))
        history.note?.let(shown::add)
        history.versions.forEach { version ->
            shown += version.name
            shown += version.plainReason
            shown += version.evaluation
        }
        val equity = EquityCard.parse(asset("equity_card.json"))
        shown += equity.model
        shown += equity.gateReason
        equity.evaluation?.let(shown::add)

        assertEquals("Textos de tarjetas sin traducir", emptySet<String>(), shown - english.keys)
    }

    @Test
    fun untranslatedTextIsShownAsIs() {
        assertEquals("Texto nuevo", CardTexts(english).translate("Texto nuevo"))
        assertEquals("Malignant", CardTexts(english).translate("Maligno"))
    }
}
