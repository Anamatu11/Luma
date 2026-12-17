package co.edu.fup.innovatech.luma.ui.i18n

import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember
import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

/**
 * Texto para mostrar que se arma lejos de la pantalla (repositorios, estados): guarda el recurso y
 * sus argumentos, y se resuelve en el idioma elegido solo cuando se muestra.
 */
sealed interface UiText {
    data class Res(@StringRes val id: Int, val args: List<Any> = emptyList()) : UiText

    /** Texto que ya viene escrito (por ejemplo, del servidor) y se muestra tal cual. */
    data class Raw(val text: String) : UiText

    fun resolve(resources: Resources): String = when (this) {
        is Res -> if (args.isEmpty()) resources.getString(id) else resources.getString(id, *args.toTypedArray())
        is Raw -> text
    }

    companion object {
        fun of(@StringRes id: Int, vararg args: Any): UiText = Res(id, args.toList())
    }
}

/** Resuelve un recurso de texto con sus argumentos; permite probar textos fuera de Compose. */
typealias TextResolver = (id: Int, args: Array<out Any>) -> String

@Composable
fun rememberTextResolver(): TextResolver {
    val resources = LocalContext.current.resources
    return remember(resources) { { id, args -> resources.getString(id, *args) } }
}

@Composable
fun UiText.asString(): String = when (this) {
    is UiText.Res -> if (args.isEmpty()) stringResource(id) else stringResource(id, *args.toTypedArray())
    is UiText.Raw -> text
}
