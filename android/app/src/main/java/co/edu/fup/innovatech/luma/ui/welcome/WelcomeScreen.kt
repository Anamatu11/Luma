package co.edu.fup.innovatech.luma.ui.welcome

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.edu.fup.innovatech.luma.R
import co.edu.fup.innovatech.luma.data.remote.PasswordLogin
import co.edu.fup.innovatech.luma.ui.components.LumaHeaderBrush
import co.edu.fup.innovatech.luma.ui.components.FitToScreen
import co.edu.fup.innovatech.luma.ui.components.LumaPalette
import co.edu.fup.innovatech.luma.ui.components.lumaCard
import co.edu.fup.innovatech.luma.ui.components.pullUp
import co.edu.fup.innovatech.luma.ui.i18n.AppLanguage
import kotlinx.coroutines.delay

private val Navy = LumaPalette.Navy
private val ScreenBackground = LumaPalette.ScreenBackground
private val FieldOutline = LumaPalette.Outline
private val MutedText = LumaPalette.Muted
private val ColombiaYellow = Color(0xFFFCD116)
private val ColombiaBlue = Color(0xFF003893)
private val ColombiaRed = Color(0xFFCE1126)
private val FieldShape = RoundedCornerShape(18.dp)
private val PillShape = RoundedCornerShape(50)

/**
 * Inicio de sesión nativo: el usuario escribe su usuario y contraseña en la app y LUMA los
 * valida contra Keycloak sin abrir el navegador (ver [PasswordLogin]).
 *
 * @param onSignIn recibe el usuario (sin espacios a los lados) y la contraseña. La contraseña no se
 *   guarda en el estado que sobrevive a la recreación de la pantalla y se borra al enviarla.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WelcomeScreen(
    isAuthenticating: Boolean,
    authenticationError: String?,
    onSignIn: (username: String, password: String) -> Unit,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    // Con el teclado abierto se muestran completos los dos campos y el botón, con un margen abajo,
    // para que el teclado nunca tape donde se escribe.
    val formRequester = remember { BringIntoViewRequester() }
    var formFocused by remember { mutableStateOf(false) }
    val imeVisible = WindowInsets.isImeVisible
    LaunchedEffect(formFocused, imeVisible) {
        if (formFocused && imeVisible) {
            delay(KEYBOARD_SETTLE_MILLIS) // espera a que termine la animación del teclado
            formRequester.bringIntoView()
        }
    }
    var username by rememberSaveable { mutableStateOf("") }
    // Campo seguro (no permite copiar ni cortar) y sin rememberSaveable: la contraseña no termina
    // en el estado guardado de la Activity.
    val passwordState = rememberTextFieldState()
    var passwordVisible by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    var showForgotPassword by rememberSaveable { mutableStateOf(false) }
    var showLanguagePicker by rememberSaveable { mutableStateOf(false) }
    val missingFieldsMessage = stringResource(R.string.auth_error_missing_fields)

    val submit = {
        if (!isAuthenticating) {
            val cleanUsername = username.trim()
            if (cleanUsername.isEmpty() || passwordState.text.isEmpty()) {
                localError = missingFieldsMessage
            } else {
                localError = null
                focusManager.clearFocus()
                val typedPassword = passwordState.text.toString()
                passwordState.clearText()
                passwordVisible = false
                onSignIn(cleanUsername, typedPassword)
            }
        }
    }

    // Sin desplazamiento: todo cabe en la pantalla. Si el celular es pequeño, FitToScreen reduce el
    // contenido de forma proporcional. Con el teclado abierto, el área visible se achica y el campo
    // activo se mantiene a la vista; el diseño conserva el tamaño de la pantalla completa.
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBackground)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        val fullHeight = maxHeight
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState()),
        ) {
          FitToScreen(modifier = Modifier.fillMaxWidth().height(fullHeight)) {
            Column(
                // Tres bloques (encabezado con logo, formulario y pie) con el mismo espacio libre entre
                // ellos: el formulario queda centrado entre el logo y el pie del equipo.
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    LoginHeader(
                        languageCode = AppLanguage.current(context).code,
                        onLanguageClick = { showLanguagePicker = true },
                    )
                    LogoCard(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .pullUp(LOGO_OVERLAP),
                    )
                }
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 28.dp)
                            .padding(top = 20.dp)
                            .onFocusChanged { formFocused = it.hasFocus }
                            .bringIntoViewRequester(formRequester)
                            .padding(bottom = KEYBOARD_MARGIN),
                    ) {
                        FieldLabel(stringResource(R.string.login_username_label))
                        OutlinedTextField(
                            value = username,
                            onValueChange = {
                                username = it.take(PasswordLogin.MAX_USERNAME_LENGTH)
                                localError = null
                            },
                            placeholder = { Text(stringResource(R.string.login_username_placeholder)) },
                            leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                            singleLine = true,
                            enabled = !isAuthenticating,
                            shape = FieldShape,
                            colors = fieldColors(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Ascii,
                                imeAction = ImeAction.Next,
                                autoCorrectEnabled = false,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { contentType = ContentType.Username },
                        )
                        Spacer(Modifier.height(18.dp))
                        FieldLabel(stringResource(R.string.login_password_label))
                        OutlinedSecureTextField(
                            state = passwordState,
                            placeholder = { Text(stringResource(R.string.login_password_placeholder)) },
                            leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = stringResource(
                                            if (passwordVisible) R.string.login_hide_password else R.string.login_show_password,
                                        ),
                                    )
                                }
                            },
                            enabled = !isAuthenticating,
                            shape = FieldShape,
                            colors = fieldColors(),
                            inputTransformation = InputTransformation.maxLengthTrim(PasswordLogin.MAX_PASSWORD_LENGTH),
                            textObfuscationMode = if (passwordVisible) {
                                TextObfuscationMode.Visible
                            } else {
                                TextObfuscationMode.RevealLastTyped
                            },
                            textObfuscationCharacter = '•',
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done,
                                autoCorrectEnabled = false,
                            ),
                            onKeyboardAction = { submit() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { contentType = ContentType.Password },
                        )
                        TextButton(
                            onClick = { showForgotPassword = true },
                            modifier = Modifier.align(Alignment.End),
                        ) {
                            Text(
                                stringResource(R.string.login_forgot_password),
                                color = Navy,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        SignInButton(isAuthenticating = isAuthenticating, onClick = submit)
                        val error = localError ?: authenticationError
                        if (error != null) {
                            Text(
                                error,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                            )
                        }
                    }
                Column(
                    modifier = Modifier.padding(horizontal = 40.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    HorizontalDivider(color = FieldOutline, modifier = Modifier.padding(bottom = 12.dp))
                    TeamFooter()
                }
            }
          }
        }
    }

    if (showForgotPassword) {
        AlertDialog(
            onDismissRequest = { showForgotPassword = false },
            icon = { Icon(Icons.Outlined.Lock, contentDescription = null, tint = Navy) },
            title = { Text(stringResource(R.string.login_forgot_password)) },
            text = { Text(stringResource(R.string.login_forgot_password_message)) },
            confirmButton = {
                TextButton(onClick = { showForgotPassword = false }) {
                    Text(stringResource(R.string.login_understood), color = Navy, fontWeight = FontWeight.SemiBold)
                }
            },
            containerColor = Color.White,
        )
    }

    if (showLanguagePicker) {
        LanguageSheet(
            selected = AppLanguage.current(context),
            onDismiss = { showLanguagePicker = false },
            onSelect = { language ->
                showLanguagePicker = false
                if (language != AppLanguage.current(context)) {
                    AppLanguage.save(context, language)
                    // Recrea la Activity para que toda la app cargue los textos del nuevo idioma.
                    context.findActivity()?.recreate()
                }
            },
        )
    }
}

private val LOGO_OVERLAP = 72.dp
private val KEYBOARD_MARGIN = 16.dp
private const val KEYBOARD_SETTLE_MILLIS = 300L

@Composable
private fun LoginHeader(languageCode: String, onLanguageClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 44.dp, bottomEnd = 44.dp))
            .background(LumaHeaderBrush)
            .drawBehind {
                // Círculos translúcidos decorativos, como en el diseño.
                drawCircle(
                    Color.White.copy(alpha = 0.06f),
                    radius = size.width * 0.42f,
                    center = Offset(size.width * 0.88f, size.height * 0.12f),
                )
                drawCircle(
                    Color.White.copy(alpha = 0.05f),
                    radius = size.width * 0.26f,
                    center = Offset(size.width * 0.04f, size.height * 0.92f),
                )
            }
            .statusBarsPadding()
            .padding(horizontal = 24.dp)
            .padding(top = 12.dp, bottom = LOGO_OVERLAP + 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LanguagePill(
            code = languageCode,
            onClick = onLanguageClick,
            modifier = Modifier.align(Alignment.End),
        )
        Spacer(Modifier.height(14.dp))
        Text(
            stringResource(R.string.login_welcome),
            color = Color.White,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun LanguagePill(code: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.language_change)
    Row(
        modifier = modifier
            .clip(PillShape)
            .background(Color.White.copy(alpha = 0.12f))
            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)), PillShape)
            .clickable(role = Role.Button, onClickLabel = description, onClick = onClick)
            .semantics { contentDescription = "$description: $code" }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Outlined.Language, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        Text(code, color = Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
        Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun LogoCard(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(144.dp)
            .lumaCard(RoundedCornerShape(30.dp), elevation = 12.dp)
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.luma_logo_vertical),
            contentDescription = stringResource(R.string.login_logo_description),
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit,
        )
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        letterSpacing = 1.5.sp,
        color = MutedText,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = Color.White,
    unfocusedContainerColor = Color.White,
    disabledContainerColor = Color.White,
    focusedBorderColor = Navy,
    unfocusedBorderColor = FieldOutline,
    focusedLeadingIconColor = Navy,
    unfocusedLeadingIconColor = Navy,
    focusedTrailingIconColor = MutedText,
    unfocusedTrailingIconColor = MutedText,
    cursorColor = Navy,
)

@Composable
private fun SignInButton(isAuthenticating: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = !isAuthenticating,
        shape = PillShape,
        color = Color.Transparent,
        contentColor = Color.White,
        modifier = Modifier
            .fillMaxWidth()
            .shadow(elevation = 10.dp, shape = PillShape, ambientColor = Navy, spotColor = Navy)
            .background(LumaHeaderBrush, PillShape),
    ) {
        Row(
            modifier = Modifier.padding(start = 24.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.width(40.dp))
            Text(
                stringResource(if (isAuthenticating) R.string.login_connecting else R.string.login_submit),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier.size(40.dp).background(Color.White.copy(alpha = 0.16f), CircleShape),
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguageSheet(
    selected: AppLanguage,
    onDismiss: () -> Unit,
    onSelect: (AppLanguage) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
    ) {
        Column(modifier = Modifier.padding(horizontal = 28.dp).padding(bottom = 32.dp)) {
            Text(
                stringResource(R.string.language_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF14202B),
            )
            Text(
                stringResource(R.string.language_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedText,
                modifier = Modifier.padding(top = 4.dp, bottom = 18.dp),
            )
            LanguageOption(
                language = AppLanguage.SPANISH,
                name = stringResource(R.string.language_spanish),
                hint = stringResource(R.string.language_spanish_hint),
                isSelected = selected == AppLanguage.SPANISH,
                onClick = { onSelect(AppLanguage.SPANISH) },
            )
            Spacer(Modifier.height(12.dp))
            LanguageOption(
                language = AppLanguage.ENGLISH,
                name = stringResource(R.string.language_english),
                hint = stringResource(R.string.language_english_hint),
                isSelected = selected == AppLanguage.ENGLISH,
                onClick = { onSelect(AppLanguage.ENGLISH) },
            )
        }
    }
}

@Composable
private fun LanguageOption(
    language: AppLanguage,
    name: String,
    hint: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isSelected) LumaPalette.SoftNavy.copy(alpha = 0.6f) else Color.White)
            .border(BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) Navy else FieldOutline), shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (isSelected) Navy else LumaPalette.SoftNavy),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                language.code,
                color = if (isSelected) Color.White else Navy,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelLarge,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = Color(0xFF14202B))
            Text(hint, style = MaterialTheme.typography.bodyMedium, color = MutedText)
        }
        if (isSelected) {
            Icon(Icons.Outlined.Check, contentDescription = null, tint = Navy)
        } else {
            Box(
                Modifier
                    .size(24.dp)
                    .border(BorderStroke(1.5.dp, FieldOutline), CircleShape),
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
            ColombiaFlag(stringResource(R.string.team_country))
        }
        val and = stringResource(R.string.team_and)
        val students = stringResource(R.string.team_students)
        val instructor = stringResource(R.string.team_instructor)
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append("$students ") }
                append(
                    listOf(
                        keepTogether("Ana Maria Tulande Chantre") + ",",
                        keepTogether("Laura Ximena Cuellar Yara"),
                        keepTogether("$and Yefry Esteban Astaiza Solano"),
                    ).joinToString(" "),
                )
            },
            style = MaterialTheme.typography.bodySmall,
            color = MutedText,
            textAlign = TextAlign.Center,
        )
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append("$instructor ") }
                append(keepTogether("Cristian Camilo Ordoñez Quintero"))
            },
            style = MaterialTheme.typography.bodySmall,
            color = MutedText,
            textAlign = TextAlign.Center,
        )
    }
}

/** Une las palabras con espacios que no se cortan: el nombre pasa completo a la línea siguiente. */
internal fun keepTogether(text: String): String = text.replace(' ', ' ')

/** Bandera de Colombia: amarillo (mitad superior), azul y rojo. */
@Composable
private fun ColombiaFlag(description: String) {
    Canvas(
        modifier = Modifier
            .size(width = 30.dp, height = 20.dp)
            .semantics { contentDescription = description },
    ) {
        val half = size.height / 2
        val quarter = size.height / 4
        drawRect(ColombiaYellow, size = Size(size.width, half))
        drawRect(ColombiaBlue, topLeft = Offset(0f, half), size = Size(size.width, quarter))
        drawRect(ColombiaRed, topLeft = Offset(0f, half + quarter), size = Size(size.width, quarter))
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
