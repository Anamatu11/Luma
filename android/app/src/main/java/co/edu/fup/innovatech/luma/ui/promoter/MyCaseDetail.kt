package co.edu.fup.innovatech.luma.ui.promoter

import co.edu.fup.innovatech.luma.ui.i18n.labelRes
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import co.edu.fup.innovatech.luma.R
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import co.edu.fup.innovatech.luma.ui.components.LumaHeaderBackRow
import co.edu.fup.innovatech.luma.ui.components.LumaPalette
import co.edu.fup.innovatech.luma.ui.components.lumaCard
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

private val Navy = LumaPalette.Navy
private val MutedText = LumaPalette.Muted

/** Colores de la acción sugerida: de más a menos prioridad. */
private fun SuggestedAction.colors(): Pair<Color, Color> = when (this) {
    SuggestedAction.PRIORITY_MEDICAL_EVALUATION -> Color(0xFFFBE3E1) to Color(0xFF8C1D18)
    SuggestedAction.NON_URGENT_MEDICAL_EVALUATION -> Color(0xFFFFF1D6) to Color(0xFF6B4A00)
    SuggestedAction.NO_CONSULTATION_NEEDED -> Color(0xFFE1F1E6) to Color(0xFF1D5B33)
}

/** Qué debe hacer el promotor según la acción sugerida. Nunca es diagnóstico ni remisión. */
@StringRes
internal fun SuggestedAction.promoterGuidanceRes(): Int = when (this) {
    SuggestedAction.PRIORITY_MEDICAL_EVALUATION -> R.string.action_guidance_priority
    SuggestedAction.NON_URGENT_MEDICAL_EVALUATION -> R.string.action_guidance_non_urgent
    SuggestedAction.NO_CONSULTATION_NEEDED -> R.string.action_guidance_none
}

/** Plural de la unidad de tiempo que envía la API (DAYS, WEEKS, MONTHS, YEARS). */
@PluralsRes
internal fun timeUnitPluralRes(unit: String): Int? = when (unit) {
    "DAYS" -> R.plurals.time_days
    "WEEKS" -> R.plurals.time_weeks
    "MONTHS" -> R.plurals.time_months
    "YEARS" -> R.plurals.time_years
    else -> null
}

@Composable
internal fun timeAmountLabel(amount: Int?, unit: String?): String? {
    if (amount == null || unit == null) return null
    val plural = timeUnitPluralRes(unit) ?: return "$amount $unit"
    return pluralStringResource(plural, amount, amount)
}

@StringRes
internal fun sexRes(sex: String): Int? = when (sex) {
    "FEMALE" -> R.string.sex_female
    "MALE" -> R.string.sex_male
    "UNDISCLOSED" -> R.string.sex_undisclosed
    else -> null
}

@Composable
internal fun sexLabel(sex: String?): String? = sex?.let { value -> sexRes(value)?.let { stringResource(it) } ?: value }

/** Etiqueta compacta de la acción sugerida para las tarjetas de la lista. */
@Composable
internal fun SuggestedActionPill(action: SuggestedAction) {
    val (container, content) = action.colors()
    Surface(shape = RoundedCornerShape(8.dp), color = container, contentColor = content) {
        Text(
            stringResource(action.labelRes()),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

private sealed interface CaseImageState {
    data object Loading : CaseImageState
    data class Loaded(val bitmap: ImageBitmap) : CaseImageState
    data class Unavailable(@StringRes val message: Int, val httpCode: Int? = null) : CaseImageState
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
                    R.string.case_detail_photo_deleted
                } else {
                    R.string.case_detail_no_photo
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
                CaseImageState.Unavailable(R.string.case_detail_photo_error)
            } else {
                CaseImageState.Loaded(bitmap.asImageBitmap())
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: HttpException) {
            CaseImageState.Unavailable(R.string.case_detail_photo_http, error.code())
        } catch (error: IOException) {
            CaseImageState.Unavailable(R.string.case_detail_photo_offline)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LumaHeaderBackRow(
            title = stringResource(R.string.case_detail_title),
            subtitle = stringResource(R.string.case_detail_read_only),
            onBack = onBack,
            backDescription = stringResource(R.string.case_detail_back),
        )
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {

        DetailCard {
            Text(
                patientName ?: stringResource(R.string.case_detail_name_unavailable),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = if (patientName == null) MutedText else Color.Unspecified,
            )
            Text(
                stringResource(R.string.my_cases_case_code, case.id.take(8)),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedText,
            )
            if (patientName == null) {
                Text(
                    stringResource(R.string.case_detail_name_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedText,
                )
            }
            Spacer(Modifier.height(2.dp))
            StatusPill(case.status)
        }

        ReviewCard(case)

        DetailCard {
            SectionTitle(stringResource(R.string.case_detail_photo))
            when (val state = imageState) {
                CaseImageState.Loading -> Box(
                    modifier = Modifier.fillMaxWidth().height(120.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = Navy)
                }
                is CaseImageState.Loaded -> Image(
                    bitmap = state.bitmap,
                    contentDescription = stringResource(R.string.case_detail_photo),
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
                    Text(
                        state.httpCode?.let { stringResource(state.message, it) } ?: stringResource(state.message),
                        style = MaterialTheme.typography.bodyMedium, color = MutedText)
                }
            }
        }

        DetailCard {
            SectionTitle(stringResource(R.string.case_detail_data))
            DataRow(stringResource(R.string.case_detail_facility), case.healthFacility)
            case.healthFacilityCode?.let { DataRow(stringResource(R.string.case_detail_reps), it) }
            DataRow(stringResource(R.string.case_detail_zone), bodyZoneLabel(case.bodyZone))
            DataRow(stringResource(R.string.case_detail_app_result), predictedClassLabel(case.predictedClass))
            timeAmountLabel(case.approxAge, case.approxAgeUnit)?.let { DataRow(stringResource(R.string.case_detail_age), it) }
            sexLabel(case.sex)?.let { DataRow(stringResource(R.string.case_detail_sex), it) }
            timeAmountLabel(case.evolutionAmount, case.evolutionUnit)
                ?.let { DataRow(stringResource(R.string.case_detail_evolution), it) }
            DataRow(stringResource(R.string.case_detail_captured), localDateTimeLabel(case.capturedAt))
            case.receivedAt?.let { DataRow(stringResource(R.string.case_detail_received), localDateTimeLabel(it)) }
        }
        Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ReviewCard(case: PromoterCaseSummary) {
    val action = case.suggestedAction
    if (action == null) {
        DetailCard {
            SectionTitle(stringResource(R.string.case_detail_review))
            Text(
                stringResource(
                    if (case.status == PromoterCaseStatus.REVIEWED) {
                        R.string.case_detail_review_legacy
                    } else {
                        R.string.case_detail_review_pending
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedText,
            )
        }
        return
    }
    val (container, content) = action.colors()
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = container,
        contentColor = content,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.case_detail_suggested_action), style = MaterialTheme.typography.labelLarge)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(content))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(action.labelRes()), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Text(stringResource(action.promoterGuidanceRes()), style = MaterialTheme.typography.bodyMedium)
            case.reviewedAt?.let {
                Text(
                    stringResource(R.string.case_detail_reviewed_at, localDateTimeLabel(it)),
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
            stringResource(R.string.case_detail_not_diagnosis),
            style = MaterialTheme.typography.bodySmall,
            color = MutedText,
        )
    }
}

@Composable
private fun DetailCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().lumaCard().padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) { content() }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Navy)
}

@Composable
private fun DataRow(label: String, value: String) {
    Column(modifier = Modifier.padding(vertical = 2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MutedText)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
