package co.edu.fup.innovatech.luma.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt

/**
 * Muestra el contenido completo sin desplazamiento: si sobra espacio, el contenido ocupa toda la
 * altura (y su `Arrangement` reparte el espacio); si no cabe, se reduce de forma proporcional.
 */
@Composable
fun FitToScreen(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val child = measurables.single()
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val natural = child.maxIntrinsicHeight(width).coerceAtLeast(1)
        val scale = minOf(1f, height.toFloat() / natural)
        val scaledWidth = (width / scale).roundToInt()
        val placeable = child.measure(
            Constraints(
                minWidth = scaledWidth,
                maxWidth = scaledWidth,
                minHeight = (height / scale).roundToInt(),
                maxHeight = Constraints.Infinity,
            ),
        )
        layout(width, height) {
            placeable.placeWithLayer(x = (width - scaledWidth) / 2, y = 0) {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0.5f, 0f)
            }
        }
    }
}
