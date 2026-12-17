package co.edu.fup.innovatech.luma.testing

import co.edu.fup.innovatech.luma.R
import org.w3c.dom.Element
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Lee los textos de la app desde `values/strings.xml` (español) y `values-en/strings.xml` (inglés)
 * para que las pruebas de JVM comprueben el texto real que ve el usuario, en los dos idiomas.
 */
class AppStrings private constructor(private val locale: Locale, folder: String) {
    val strings: Map<String, String>
    val plurals: Map<String, Map<String, String>>

    init {
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File(RES_DIR, "$folder/strings.xml"))
        strings = document.getElementsByTagName("string").elements()
            .associate { it.getAttribute("name") to unescape(it.textContent) }
        plurals = document.getElementsByTagName("plurals").elements().associate { plural ->
            plural.getAttribute("name") to plural.getElementsByTagName("item").elements()
                .associate { it.getAttribute("quantity") to unescape(it.textContent) }
        }
    }

    /** Texto de un recurso `R.string`, con sus argumentos como lo hace Android. */
    fun get(id: Int, vararg args: Any): String {
        val name = nameOf(R.string::class.java, id)
        val text = strings[name] ?: error("Falta el texto $name en $locale")
        return if (args.isEmpty()) text else String.format(locale, text, *args)
    }

    /** Texto de un recurso `R.plurals` (uno u otros; suficiente para español e inglés). */
    fun quantity(id: Int, count: Int, vararg args: Any): String {
        val name = nameOf(R.plurals::class.java, id)
        val items = plurals[name] ?: error("Falta el plural $name en $locale")
        val text = items[if (count == 1) "one" else "other"] ?: error("Falta una forma de $name")
        return String.format(locale, text, *args)
    }

    companion object {
        private val RES_DIR = listOf("src/main/res", "app/src/main/res").map(::File).first { it.isDirectory }

        val spanish by lazy { AppStrings(Locale.forLanguageTag("es"), "values") }
        val english by lazy { AppStrings(Locale.ENGLISH, "values-en") }

        private fun nameOf(resources: Class<*>, id: Int): String =
            resources.fields.firstOrNull { it.getInt(null) == id }?.name
                ?: error("No existe el recurso $id en ${resources.simpleName}")

        /** Quita los escapes de Android: \' \" \\ \n y \@ al inicio. */
        private fun unescape(raw: String): String {
            val out = StringBuilder()
            var index = 0
            while (index < raw.length) {
                val char = raw[index]
                if (char == '\\' && index + 1 < raw.length) {
                    val next = raw[index + 1]
                    out.append(if (next == 'n') '\n' else next)
                    index += 2
                } else {
                    out.append(char)
                    index++
                }
            }
            return out.toString()
        }

        private fun org.w3c.dom.NodeList.elements(): List<Element> =
            (0 until length).map { item(it) as Element }
    }
}
