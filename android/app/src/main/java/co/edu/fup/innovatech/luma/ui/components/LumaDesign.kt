package co.edu.fup.innovatech.luma.ui.components

import co.edu.fup.innovatech.luma.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import android.graphics.BitmapFactory
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Colores compartidos del diseño de LUMA: encabezado azul, fondo claro y tarjetas blancas. */
object LumaPalette {
    val Navy = Color(0xFF0B3A66)
    val NavyLight = Color(0xFF1F5F93)
    val ScreenBackground = Color(0xFFEFF3F8)
    val SoftNavy = Color(0xFFE6EDF5)
    val Outline = Color(0xFFDCE3EB)
    val Divider = Color(0xFFEDF1F5)
    val Muted = Color(0xFF5B6773)
    val Online = Color(0xFF3DDC84)
    val Danger = Color(0xFFB3261E)
}

/** Degradado horizontal del encabezado: al depender solo del ancho, las franjas encajan sin cortes. */
val LumaHeaderBrush: Brush = Brush.horizontalGradient(listOf(LumaPalette.Navy, LumaPalette.NavyLight))

val LumaCardShape = RoundedCornerShape(22.dp)
private val PillShape = RoundedCornerShape(50)

/**
 * Pinta detrás del elemento el fondo azul del encabezado con las esquinas inferiores curvas.
 * [extendBelow] lo prolonga por debajo para que la tarjeta siguiente quede montada encima.
 */
fun Modifier.lumaHeaderBackdrop(extendBelow: Dp = 0.dp, cornerRadius: Dp = 36.dp): Modifier =
    drawBehind {
        val radius = CornerRadius(cornerRadius.toPx())
        val path = Path().apply {
            addRoundRect(
                RoundRect(
                    rect = Rect(0f, 0f, size.width, size.height + extendBelow.toPx()),
                    topLeft = CornerRadius.Zero,
                    topRight = CornerRadius.Zero,
                    bottomRight = radius,
                    bottomLeft = radius,
                ),
            )
        }
        drawPath(path, LumaHeaderBrush)
    }

/**
 * Ensancha el elemento [amount] hacia cada lado, sobre el margen del contenedor. Sirve para que
 * una lista con `contentPadding` lateral no recorte la sombra de sus tarjetas.
 */
fun Modifier.bleedHorizontal(amount: Dp): Modifier = layout { measurable, constraints ->
    val extra = amount.roundToPx()
    val placeable = measurable.measure(
        constraints.copy(
            minWidth = constraints.minWidth + 2 * extra,
            maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth + 2 * extra else constraints.maxWidth,
        ),
    )
    val width = (placeable.width - 2 * extra).coerceAtLeast(0)
    layout(width, placeable.height) { placeable.place(-extra, 0) }
}

/**
 * Sube el elemento [amount] sobre el anterior (que se dibuja debajo), sin dejar hueco abajo.
 * Sirve para montar la primera tarjeta sobre el encabezado azul.
 */
fun Modifier.pullUp(amount: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val shift = amount.roundToPx()
    layout(placeable.width, (placeable.height - shift).coerceAtLeast(0)) { placeable.place(0, -shift) }
}

/** Tarjeta blanca con sombra suave azulada. */
fun Modifier.lumaCard(shape: Shape = LumaCardShape, elevation: Dp = 10.dp): Modifier =
    this
        .shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = LumaPalette.Navy.copy(alpha = 0.18f),
            spotColor = LumaPalette.Navy.copy(alpha = 0.18f),
        )
        .clip(shape)
        .background(Color.White)

@Composable
fun LumaCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 18.dp,
    spacing: Dp = 8.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .lumaCard()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

/** Logo horizontal de LUMA (assets/luma-logo-horizontal.png) en una píldora blanca. */
@Composable
fun LumaLogoPill(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val logo = remember {
        runCatching {
            context.assets.open("luma-logo-horizontal.png").use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
        }.getOrNull()
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (logo != null) {
            Image(
                bitmap = logo,
                contentDescription = "LUMA",
                contentScale = ContentScale.Fit,
                modifier = Modifier.height(40.dp).width(112.dp),
            )
        } else {
            Text("LUMA", color = LumaPalette.Navy, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        }
    }
}

/** Barra superior sobre el degradado: logo a la izquierda y chips de estado a la derecha. */
@Composable
fun LumaTopBar(
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(LumaHeaderBrush)
            .height(68.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LumaLogoPill()
        Spacer(Modifier.weight(1f))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = trailing,
        )
    }
}

/** Chip translúcido para el encabezado azul; [dotColor] muestra un punto de estado. */
@Composable
fun LumaHeaderChip(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    dotColor: Color? = null,
    description: String? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .clip(PillShape)
            .background(Color.White.copy(alpha = 0.14f))
            .border(1.dp, Color.White.copy(alpha = 0.22f), PillShape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (dotColor != null) {
            Box(Modifier.size(7.dp).background(dotColor, CircleShape))
        }
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        }
        Text(
            text,
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Bloque de título sobre el degradado (sigue a [LumaTopBar]): etiqueta opcional, título y
 * subtítulo en blanco, centrados.
 */
@Composable
fun LumaHeaderTitle(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    subtitle: String? = null,
    extendBelow: Dp = 36.dp,
    bottomPadding: Dp = 20.dp,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .lumaHeaderBackdrop(extendBelow = extendBelow)
            .padding(start = 24.dp, end = 24.dp, top = 2.dp, bottom = bottomPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        eyebrow?.let {
            Text(
                it.uppercase(),
                color = Color.White.copy(alpha = 0.75f),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.6.sp,
                textAlign = TextAlign.Center,
            )
        }
        Text(
            title,
            color = Color.White,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        subtitle?.let {
            Text(
                it,
                color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Encabezado azul de una pantalla de detalle: botón de volver, título y subtítulo en blanco. */
@Composable
fun LumaHeaderBackRow(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    backDescription: String = stringResource(R.string.common_back),
    extendBelow: Dp = 30.dp,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .lumaHeaderBackdrop(extendBelow = extendBelow)
            .padding(start = 8.dp, end = 20.dp, top = 2.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = backDescription,
                tint = Color.White,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            subtitle?.let {
                Text(it, color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/** Botón principal: píldora con el degradado azul y sombra. */
@Composable
fun LumaPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    height: Dp = 54.dp,
) {
    Row(
        modifier = modifier
            .heightIn(min = height)
            .alpha(if (enabled) 1f else 0.5f)
            .shadow(
                elevation = if (enabled) 8.dp else 0.dp,
                shape = PillShape,
                ambientColor = LumaPalette.Navy.copy(alpha = 0.35f),
                spotColor = LumaPalette.Navy.copy(alpha = 0.35f),
            )
            .clip(PillShape)
            .background(LumaHeaderBrush)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (trailingIcon != null) Spacer(Modifier.width(40.dp))
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text,
            color = Color.White,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = if (trailingIcon != null) Modifier.weight(1f) else Modifier,
        )
        if (trailingIcon != null) {
            Box(
                modifier = Modifier.size(40.dp).background(Color.White.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(trailingIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/** Botón secundario: píldora blanca con borde. [contentColor] permite el rojo de cerrar sesión. */
@Composable
fun LumaSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    contentColor: Color = LumaPalette.Navy,
    height: Dp = 54.dp,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = PillShape,
        color = Color.White,
        contentColor = contentColor,
        border = BorderStroke(1.dp, if (contentColor == LumaPalette.Navy) LumaPalette.Outline else contentColor.copy(alpha = 0.45f)),
        modifier = modifier.heightIn(min = height).alpha(if (enabled) 1f else 0.5f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (leadingIcon != null) {
                Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Etiqueta de sección en mayúsculas, espaciada, como en el perfil. */
@Composable
fun LumaSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = LumaPalette.Muted,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.2.sp,
        modifier = modifier.padding(start = 6.dp),
    )
}

/** Ícono en un círculo azul suave, para tarjetas de resumen. */
@Composable
fun LumaIconBubble(icon: ImageVector, modifier: Modifier = Modifier, size: Dp = 38.dp, filled: Boolean = false) {
    Box(
        modifier = modifier
            .size(size)
            .background(if (filled) LumaPalette.Navy else LumaPalette.SoftNavy, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (filled) Color.White else LumaPalette.Navy,
            modifier = Modifier.size(size * 0.52f),
        )
    }
}

private val GoodContainer = Color(0xFFE3F5EC)
private val GoodContent = Color(0xFF1D6B45)
private val BadContainer = Color(0xFFFBE3E1)
private val BadContent = Color(0xFF8C1D18)

/** Chip de estado: verde con check si [good], rojo si no. */
@Composable
fun LumaStatusChip(text: String, good: Boolean, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(PillShape)
            .background(if (good) GoodContainer else BadContainer)
            .padding(start = 8.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            if (good) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
            contentDescription = null,
            tint = if (good) GoodContent else BadContent,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text,
            color = if (good) GoodContent else BadContent,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** Etiqueta pequeña azul suave (rol, resultado posible, "En uso"). */
@Composable
fun LumaTag(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        color = LumaPalette.Navy,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        modifier = modifier
            .clip(PillShape)
            .background(LumaPalette.SoftNavy)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** Nota informativa sobre fondo azul suave, con ícono de información. */
@Composable
fun LumaInfoNote(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(LumaPalette.SoftNavy)
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(Icons.Outlined.Info, contentDescription = null, tint = LumaPalette.Navy, modifier = Modifier.size(20.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = LumaPalette.Navy.copy(alpha = 0.85f))
    }
}

/** Título de sección dentro del contenido (azul, negrita). */
@Composable
fun LumaSectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = LumaPalette.Navy,
        modifier = modifier,
    )
}

/** Barra de avance con pista azul suave y relleno en degradado. */
@Composable
fun LumaProgressBar(fraction: Float, modifier: Modifier = Modifier, height: Dp = 10.dp) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(PillShape)
            .background(LumaPalette.SoftNavy),
    ) {
        val value = fraction.coerceIn(0f, 1f)
        if (value > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(value)
                    .height(height)
                    .clip(PillShape)
                    .background(LumaHeaderBrush),
            )
        }
    }
}
