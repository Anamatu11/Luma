package co.edu.fup.innovatech.luma.ui.promoter

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.HideImage
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.edu.fup.innovatech.luma.data.remote.AccessTokenProvider
import co.edu.fup.innovatech.luma.data.remote.LumaCasesRepository
import co.edu.fup.innovatech.luma.data.remote.PromoterCaseStatus
import co.edu.fup.innovatech.luma.data.remote.PromoterCaseSummary
import co.edu.fup.innovatech.luma.domain.model.SuggestedAction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException

private val Navy = Color(0xFF0B3A66)
private val ScreenBackground = Color(0xFFF7F9FC)
private val CardOutline = Color(0xFFE1E4E8)
private val MutedText = Color(0xFF5B6773)

/** Colores de la acción sugerida: de más a menos prioridad. */
private fun SuggestedAction.colors(): Pair<Color, Color> = when (this) {
    SuggestedAction.PRIORITY_MEDICAL_EVALUATION -> Color(0xFFFBE3E1) to Color(0xFF8C1D18)
    SuggestedAction.NON_URGENT_MEDICAL_EVALUATION -> Color(0xFFFFF1D6) to Color(0xFF6B4A00)
    SuggestedAction.NO_CONSULTATION_NEEDED -> Color(0xFFE1F1E6) to Color(0xFF1D5B33)
}

/** Qué debe hacer el promotor según la acción sugerida. Nunca es diagnóstico ni remisión. */
internal fun SuggestedAction.promoterGuidance(): String = when (this) {
    SuggestedAction.PRIORITY_MEDICAL_EVALUATION ->
        "Busque a la persona lo antes posible y oriéntela a pedir cita con su médico general."
    SuggestedAction.NON_URGENT_MEDICAL_EVALUATION ->
        "Oriente a la persona a pedir cita con su médico general en las próximas semanas."
    SuggestedAction.NO_CONSULTATION_NEEDED ->
        "Infórmele a la persona. Si la lesión cambia, crece, sangra o le preocupa, debe consultar."
}

internal fun timeAmountLabel(amount: Int?, unit: String?): String? {
    if (amount == null || unit == null) return null
    val (singular, plural) = when (unit) {
        "DAYS" -> "día" to "días"
        "WEEKS" -> "semana" to "semanas"
        "MONTHS" -> "mes" to "meses"
        "YEARS" -> "año" to "años"
        else -> return "$amount $unit"
    }
    return "$amount ${if (amount == 1) singular else plural}"
}

internal fun sexLabel(sex: String?): String? = when (sex) {
    "FEMALE" -> "Femenino"
    "MALE" -> "Masculino"
    "UNDISCLOSED" -> "No informado"
    null -> null
    else -> sex
}

/** Etiqueta compacta de la acción sugerida para las tarjetas de la lista. */
@Composable
internal fun SuggestedActionPill(action: SuggestedAction) {
    val (container, content) = action.colors()
    Surface(shape = RoundedCornerShape(8.dp), color = container, contentColor = content) {
        Text(
            action.displayLabel,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

private sealed interface CaseImageState {
    data object Loading : CaseImageState
    data class Loaded(val bitmap: ImageBitmap) : CaseImageState
    data class Unavailable(val message: String) : CaseImageState
}

/** Detalle de solo lectura de un caso propio: el promotor no puede editarlo. */
@Composable
internal fun MyCaseDetail(
    case: PromoterCaseSummary,
    patientName: String?,
    casesRepository: LumaCasesRepository,
    accessTokenProvider: AccessTokenProvider,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var imageState by remember(case.id) { mutableStateOf<CaseImageState>(CaseImageState.Loading) }

    LaunchedEffect(case.id, case.imageAvailable) {
        if (!case.imageAvailable) {
            imageState = CaseImageState.Unavailable(
                if (case.status == PromoterCaseStatus.REVIEWED) {
                    "La foto se borró después de la revisión porque la persona no autorizó " +
                        "su uso para entrenar la IA."
                } else {
                    "Este caso no tiene foto disponible."
                },
            )
            return@LaunchedEffect
        }
        imageState = try {
            val bytes = casesRepository.caseImage(accessTokenProvider.freshAccessToken(), case.id)
            val bitmap = withContext(Dispatchers.Default) {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
            if (bitmap == null) {
                CaseImageState.Unavailable("No se pudo mostrar la foto.")
            } else {
                CaseImageState.Loaded(bitmap.asImageBitmap())
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: HttpException) {
            CaseImageState.Unavailable("No se pudo descargar la foto (${error.code()}).")
        } catch (error: IOException) {
            CaseImageState.Unavailable("Sin conexión: la foto se verá cuando haya internet.")
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ScreenBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Volver a Mis casos")
            }
            Column {
                Text(
                    "Detalle del caso",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text("Solo lectura", style = MaterialTheme.typography.labelMedium, color = MutedText)
            }
        }

        DetailCard {
            Text(
                patientName ?: "Nombre no disponible en este teléfono",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = if (patientName == null) MutedText else Color.Unspecified,
            )
            Text(
                "Caso ${case.id.take(8)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MutedText,
            )
            if (patientName == null) {
                Text(
                    "El nombre solo se guarda en el teléfono donde se registró el caso.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedText,
                )
            }
            Spacer(Modifier.height(2.dp))
            StatusPill(case.status)
        }

        ReviewCard(case)

        DetailCard {
            SectionTitle("Foto de la lesión")
            when (val state = imageState) {
                CaseImageState.Loading -> Box(
                    modifier = Modifier.fillMaxWidth().height(120.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = Navy)
                }
                is CaseImageState.Loaded -> Image(
                    bitmap = state.bitmap,
                    contentDescription = "Foto de la lesión",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(12.dp)),
                )
                is CaseImageState.Unavailable -> Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.HideImage, contentDescription = null, tint = MutedText)
                    Text(state.message, style = MaterialTheme.typography.bodyMedium, color = MutedText)
                }
            }
        }

        DetailCard {
            SectionTitle("Datos del caso")
            DataRow("Centro de salud", case.healthFacility)
            case.healthFacilityCode?.let { DataRow("Código REPS", it) }
            DataRow("Zona del cuerpo", bodyZoneLabel(case.bodyZone))
            DataRow("Resultado orientativo de la app", predictedClassLabel(case.predictedClass))
            timeAmountLabel(case.approxAge, case.approxAgeUnit)?.let { DataRow("Edad aproximada", it) }
            sexLabel(case.sex)?.let { DataRow("Sexo", it) }
            timeAmountLabel(case.evolutionAmount, case.evolutionUnit)
                ?.let { DataRow("Tiempo con la lesión", it) }
            DataRow("Fecha de captura", localDateTimeLabel(case.capturedAt))
            case.receivedAt?.let { DataRow("Recibido en el servidor", localDateTimeLabel(it)) }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ReviewCard(case: PromoterCaseSummary) {
    val action = case.suggestedAction
    if (action == null) {
        DetailCard {
            SectionTitle("Revisión del dermatólogo")
            Text(
                if (case.status == PromoterCaseStatus.REVIEWED) {
                    "El caso fue revisado antes de que existieran las acciones sugeridas. " +
                        "Consulte con el equipo de LUMA si necesita orientación."
                } else {
                    "En revisión: el dermatólogo aún no ha revisado este caso."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MutedText,
            )
        }
        return
    }
    val (container, content) = action.colors()
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = container,
        contentColor = content,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Acción sugerida por el dermatólogo", style = MaterialTheme.typography.labelLarge)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(content))
                Spacer(Modifier.width(8.dp))
                Text(action.displayLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Text(action.promoterGuidance(), style = MaterialTheme.typography.bodyMedium)
            case.reviewedAt?.let {
                Text(
                    "Revisado el ${localDateTimeLabel(it)}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
        modifier = Modifier.padding(horizontal = 4.dp),
    ) {
        Icon(Icons.Outlined.Info, contentDescription = null, tint = MutedText, modifier = Modifier.size(18.dp))
        Text(
            "Esto no es un diagnóstico ni una remisión. El médico general valora a la persona " +
                "y, si hace falta, la remite por su EPS.",
            style = MaterialTheme.typography.bodySmall,
            color = MutedText,
        )
    }
}

@Composable
private fun DetailCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardOutline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) { content() }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun DataRow(label: String, value: String) {
    Column(modifier = Modifier.padding(vertical = 2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MutedText)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
