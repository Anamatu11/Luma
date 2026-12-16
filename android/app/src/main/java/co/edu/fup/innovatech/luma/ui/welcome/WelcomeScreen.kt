package co.edu.fup.innovatech.luma.ui.welcome

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt
import co.edu.fup.innovatech.luma.R
import co.edu.fup.innovatech.luma.domain.model.UserRole

private val Navy = Color(0xFF0B3A66)
private val NavyLight = Color(0xFF3D6489)
private val ScreenBackground = Color(0xFFF4F6F9)
private val CardOutline = Color(0xFFE1E4E8)
private val MutedText = Color(0xFF5B6773)
private val ColombiaYellow = Color(0xFFFCD116)
private val ColombiaBlue = Color(0xFF003893)
private val ColombiaRed = Color(0xFFCE1126)

private data class RoleInfo(val role: UserRole, val title: String, val description: String, val icon: ImageVector)

private val ROLES = listOf(
    RoleInfo(
        UserRole.HEALTH_WORKER,
        "Promotor",
        "Fotografía la lesión y recibe una orientación con IA, sin internet",
        Icons.Outlined.PhotoCamera,
    ),
    RoleInfo(
        UserRole.CLINICAL_REVIEWER,
        "Revisor clínico",
        "Dermatólogo que valida etiquetas y tono de piel para mejorar la IA",
        Icons.Outlined.AssignmentTurnedIn,
    ),
    RoleInfo(
        UserRole.ADMIN,
        "Administrador",
        "Mide la equidad y bloquea versiones con brecha entre tonos",
        Icons.Outlined.BarChart,
    ),
)

/**
 * Pantalla de bienvenida e inicio de sesión.
 *
 * @param onRoleSelected abre un perfil de prueba (solo compilaciones de desarrollo). En release es
 *   null: las tarjetas de roles son informativas, porque el rol lo asigna LUMA en el servidor.
 */
@Composable
fun WelcomeScreen(
    isAuthenticating: Boolean,
    authenticationError: String?,
    onSignIn: () -> Unit,
    onRoleSelected: ((UserRole) -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBackground)
            .safeDrawingPadding(),
    ) {
        FitToScreen(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        painter = painterResource(R.drawable.luma_logo_vertical),
                        contentDescription = "LUMA, tamizaje cutáneo equitativo",
                        modifier = Modifier.fillMaxWidth().height(160.dp),
                        contentScale = ContentScale.Fit,
                    )
                    Spacer(Modifier.height(22.dp))
                    SignInButton(isAuthenticating, onSignIn)
                    if (authenticationError != null) {
                        Text(
                            authenticationError,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        )
                    }
                }
                Column(modifier = Modifier.padding(vertical = 18.dp)) {
                    Text(
                        "ROLES DEL SISTEMA",
                        style = MaterialTheme.typography.labelLarge,
                        letterSpacing = 1.5.sp,
                        color = MutedText,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    )
                    RolesCard(onRoleSelected)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    HorizontalDivider(color = CardOutline, modifier = Modifier.padding(bottom = 12.dp))
                    TeamFooter()
                }
            }
        }
    }
}

/**
 * Muestra el contenido completo sin desplazamiento: si sobra espacio, el contenido ocupa toda la
 * altura (y su `Arrangement` reparte el espacio); si no cabe, se reduce de forma proporcional.
 */
@Composable
private fun FitToScreen(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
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

@Composable
private fun SignInButton(isAuthenticating: Boolean, onSignIn: () -> Unit) {
    Surface(
        onClick = onSignIn,
        enabled = !isAuthenticating,
        shape = RoundedCornerShape(50),
        color = Navy,
        contentColor = Color.White,
        modifier = Modifier
            .fillMaxWidth()
            .shadow(elevation = 10.dp, shape = RoundedCornerShape(50), ambientColor = Navy, spotColor = Navy),
    ) {
        Row(
            modifier = Modifier.padding(start = 24.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
            Text(
                if (isAuthenticating) "Conectando…" else "Iniciar sesión con LUMA",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier.size(40.dp).background(NavyLight, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (isAuthenticating) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                } else {
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

@Composable
private fun RolesCard(onRoleSelected: ((UserRole) -> Unit)?) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardOutline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            ROLES.forEachIndexed { index, info ->
                RoleRow(info, onRoleSelected)
                if (index < ROLES.lastIndex) HorizontalDivider(color = CardOutline)
            }
        }
    }
}

@Composable
private fun RoleRow(info: RoleInfo, onRoleSelected: ((UserRole) -> Unit)?) {
    val clickable = onRoleSelected != null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (clickable) {
                    Modifier.clickable(role = Role.Button, onClickLabel = "Abrir perfil de prueba") {
                        onRoleSelected?.invoke(info.role)
                    }
                } else {
                    Modifier
                },
            )
            .semantics { contentDescription = "${info.title}: ${info.description}" }
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(info.icon, contentDescription = null, tint = Navy, modifier = Modifier.size(26.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(info.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(info.description, style = MaterialTheme.typography.bodyMedium, color = MutedText)
        }
        if (clickable) {
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MutedText,
            )
        }
    }
}

@Composable
private fun TeamFooter() {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "TEAM INNOVATECH",
                style = MaterialTheme.typography.titleSmall,
                letterSpacing = 2.sp,
                fontWeight = FontWeight.Bold,
                color = Navy,
            )
            ColombiaFlag()
        }
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append("Estudiantes: ") }
                append(
                    listOf(
                        keepTogether("Ana Maria Tulande Chantre") + ",",
                        keepTogether("Laura Ximena Cuellar Yara"),
                        keepTogether("y Yefry Esteban Astaiza Solano"),
                    ).joinToString(" "),
                )
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MutedText,
            textAlign = TextAlign.Center,
        )
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append("Instructor: ") }
                append(keepTogether("Cristian Camilo Ordoñez Quintero"))
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MutedText,
            textAlign = TextAlign.Center,
        )
    }
}

/** Une las palabras con espacios que no se cortan: el nombre pasa completo a la línea siguiente. */
internal fun keepTogether(text: String): String = text.replace(' ', '\u00A0')

/** Bandera de Colombia: amarillo (mitad superior), azul y rojo. */
@Composable
private fun ColombiaFlag() {
    Canvas(
        modifier = Modifier
            .size(width = 30.dp, height = 20.dp)
            .semantics { contentDescription = "Colombia" },
    ) {
        val half = size.height / 2
        val quarter = size.height / 4
        drawRect(ColombiaYellow, size = Size(size.width, half))
        drawRect(ColombiaBlue, topLeft = Offset(0f, half), size = Size(size.width, quarter))
        drawRect(ColombiaRed, topLeft = Offset(0f, half + quarter), size = Size(size.width, quarter))
    }
}
