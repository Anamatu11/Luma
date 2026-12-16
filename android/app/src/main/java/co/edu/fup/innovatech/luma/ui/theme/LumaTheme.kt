package co.edu.fup.innovatech.luma.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LumaColors = lightColorScheme(
    // Azul oscuro de la barra de navegación, para que botones y barra se vean uniformes.
    primary = Color(0xFF0B3A66),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE8F1),
    onPrimaryContainer = Color(0xFF173B5C),
    secondary = Color(0xFF0B3A66),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE8F1),
    onSecondaryContainer = Color(0xFF173B5C),
    background = Color(0xFFF2F3F4),
    onBackground = Color(0xFF1E2C38),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1E2C38),
    surfaceVariant = Color(0xFFE8EAEC),
    onSurfaceVariant = Color(0xFF465461),
    outline = Color(0xFFB9C0C6),
)

@Composable
fun LumaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LumaColors,
        content = content,
    )
}
