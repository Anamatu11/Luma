package co.edu.fup.innovatech.luma.ui.i18n

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * Idiomas de la app. El usuario lo elige en el inicio de sesión y queda guardado en el celular;
 * [wrap] lo aplica a la Activity para que `stringResource` lea `values` (es) o `values-en` (en).
 */
enum class AppLanguage(val tag: String, val code: String, localeTag: String) {
    SPANISH("es", "ES", "es-CO"),
    ENGLISH("en", "EN", "en-US"),
    ;

    /** Idioma y país para textos, fechas y números (español de Colombia o inglés). */
    val locale: Locale = Locale.forLanguageTag(localeTag)

    companion object {
        private const val PREFS = "luma_preferences"
        private const val KEY_LANGUAGE = "app_language"

        /** Idioma guardado; si nunca se eligió, inglés solo si el celular está en inglés. */
        fun current(context: Context): AppLanguage {
            val saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_LANGUAGE, null)
            return fromTag(saved) ?: fromSystem(Locale.getDefault())
        }

        fun save(context: Context, language: AppLanguage) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LANGUAGE, language.tag)
                .apply()
        }

        fun fromTag(tag: String?): AppLanguage? = entries.firstOrNull { it.tag == tag }

        fun fromSystem(locale: Locale): AppLanguage =
            if (locale.language == ENGLISH.tag) ENGLISH else SPANISH

        /** Contexto con el idioma elegido; se usa en `attachBaseContext` de la Activity. */
        fun wrap(base: Context): Context {
            val language = current(base)
            // También es el idioma por defecto al dar formato a fechas y números en la app.
            Locale.setDefault(language.locale)
            val configuration = Configuration(base.resources.configuration)
            configuration.setLocale(language.locale)
            return base.createConfigurationContext(configuration)
        }
    }
}
