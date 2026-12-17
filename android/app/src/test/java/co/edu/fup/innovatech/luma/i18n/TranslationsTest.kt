package co.edu.fup.innovatech.luma.i18n

import co.edu.fup.innovatech.luma.testing.AppStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Cada texto en español debe tener su traducción al inglés, con los mismos argumentos. */
class TranslationsTest {
    private val es = AppStrings.spanish
    private val en = AppStrings.english
    private val placeholder = Regex("%(\\d+\\$)?[-#+ 0,(]*\\d*(\\.\\d+)?[sdf]")

    @Test
    fun everySpanishTextHasAnEnglishTranslation() {
        assertEquals("Textos sin traducir", emptySet<String>(), es.strings.keys - en.strings.keys)
        assertEquals("Textos solo en inglés", emptySet<String>(), en.strings.keys - es.strings.keys)
        assertEquals("Plurales sin traducir", emptySet<String>(), es.plurals.keys - en.plurals.keys)
    }

    @Test
    fun translationsKeepTheSameArguments() {
        es.strings.forEach { (name, spanish) ->
            val english = en.strings.getValue(name)
            assertEquals("Argumentos de $name", argumentsOf(spanish), argumentsOf(english))
        }
        es.plurals.forEach { (name, forms) ->
            assertEquals("Argumentos de $name", argumentsOf(forms.getValue("other")), argumentsOf(en.plurals.getValue(name).getValue("other")))
        }
    }

    @Test
    fun noTextIsEmpty() {
        (es.strings + en.strings).forEach { (name, text) -> assertTrue("$name está vacío", text.isNotBlank()) }
    }

    private fun argumentsOf(text: String) = placeholder.findAll(text).map { it.value }.toSortedSet()
}
