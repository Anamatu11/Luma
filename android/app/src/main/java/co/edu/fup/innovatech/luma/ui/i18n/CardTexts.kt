package co.edu.fup.innovatech.luma.ui.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.google.gson.JsonParser
import java.io.IOException

/**
 * Traduce los textos que la app muestra de las tarjetas de modelo y del historial de versiones.
 * Las tarjetas no se modifican (son la salida de la canalización y la Compuerta): la traducción
 * vive aparte en [ASSET]. Un texto sin traducción se muestra tal cual, en español.
 */
class CardTexts(private val translations: Map<String, String>) {
    fun translate(text: String): String = translations[text] ?: text

    companion object {
        const val ASSET = "i18n/card_texts_en.json"

        /** En español no hay nada que traducir. */
        val SPANISH = CardTexts(emptyMap())

        /** Lee el archivo de traducciones; las claves que empiezan por "_" son comentarios. */
        fun parse(json: String): Map<String, String> =
            JsonParser.parseString(json).asJsonObject.entrySet()
                .filterNot { (key, _) -> key.startsWith("_") }
                .associate { (key, value) -> key to value.asString }
    }
}

/** Traductor de textos de tarjetas para el idioma elegido en la app. */
@Composable
fun rememberCardTexts(): CardTexts {
    val context = LocalContext.current
    val language = AppLanguage.current(context)
    return remember(language) {
        if (language == AppLanguage.SPANISH) {
            CardTexts.SPANISH
        } else {
            try {
                val json = context.assets.open(CardTexts.ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() }
                CardTexts(CardTexts.parse(json))
            } catch (error: IOException) {
                CardTexts.SPANISH
            }
        }
    }
}
