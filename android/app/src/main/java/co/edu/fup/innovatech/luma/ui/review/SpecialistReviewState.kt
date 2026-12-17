package co.edu.fup.innovatech.luma.ui.review

import co.edu.fup.innovatech.luma.ui.i18n.UiText
import co.edu.fup.innovatech.luma.ui.i18n.TextResolver
import co.edu.fup.innovatech.luma.ui.i18n.pluralRes
import co.edu.fup.innovatech.luma.ui.i18n.reviewLabelRes
import co.edu.fup.innovatech.luma.ui.i18n.labelRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import co.edu.fup.innovatech.luma.R
import androidx.compose.ui.res.stringResource
import co.edu.fup.innovatech.luma.domain.model.BodyZone
import co.edu.fup.innovatech.luma.domain.model.CaseStatus
import co.edu.fup.innovatech.luma.domain.model.ClinicalReview
import co.edu.fup.innovatech.luma.domain.model.Evolution
import co.edu.fup.innovatech.luma.domain.model.EvolutionUnit
import co.edu.fup.innovatech.luma.domain.model.LesionClass
import co.edu.fup.innovatech.luma.domain.model.ReviewDraft
import co.edu.fup.innovatech.luma.domain.model.ReviewOutcome
import co.edu.fup.innovatech.luma.domain.model.ReviewQueueFilter
import co.edu.fup.innovatech.luma.domain.model.ReviewQueueSort
import co.edu.fup.innovatech.luma.domain.model.ReviewableCaseSummary
import co.edu.fup.innovatech.luma.domain.model.Sex
import co.edu.fup.innovatech.luma.domain.model.FitzpatrickGroup
import co.edu.fup.innovatech.luma.data.local.HealthFacility
import co.edu.fup.innovatech.luma.ui.admin.DateRange
import co.edu.fup.innovatech.luma.ui.admin.municipalityFor
import java.text.Collator
import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap
import java.util.Locale
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId

/** Estado visual explícito de la bandeja de revisión (F2.1), sin simular datos ni sesiones. */
sealed interface ReviewQueueUiState {
    data object Loading : ReviewQueueUiState
    data object ServiceNotConnected : ReviewQueueUiState
    data object SignInRequired : ReviewQueueUiState
    data object ForbiddenRole : ReviewQueueUiState
    data class Error(val message: UiText) : ReviewQueueUiState
    data class Ready(val allCases: List<ReviewableCaseSummary>) : ReviewQueueUiState
}

/** Estado del envío del formulario de revisión clínica en F2.2. */
sealed interface ReviewSubmissionUiState {
    data object Idle : ReviewSubmissionUiState
    data object Submitting : ReviewSubmissionUiState
    data class Saved(val review: ClinicalReview) : ReviewSubmissionUiState
    data class Error(val message: UiText) : ReviewSubmissionUiState
}

/** Estado visual explícito del historial de revisiones completadas (F2.4). */
sealed interface ReviewedHistoryUiState {
    data object Loading : ReviewedHistoryUiState
    data object ServiceNotConnected : ReviewedHistoryUiState
    data object SignInRequired : ReviewedHistoryUiState
    data object ForbiddenRole : ReviewedHistoryUiState
    data class Error(val message: UiText) : ReviewedHistoryUiState
    data class Ready(val reviews: List<ClinicalReview>) : ReviewedHistoryUiState
}

/** Resumen cuantitativo de concordancia y correcciones mostradas en el encabezado de F2.4. */
data class ReviewedHistoryStats(
    val totalCount: Int,
    val correctedCount: Int,
    val confirmedCount: Int,
)

object LesionPhotoZoom {
    const val MIN: Float = 1.0f
    const val MAX: Float = 3.0f
    const val STEP: Float = 0.5f

    fun clamp(scale: Float): Float = scale.coerceIn(MIN, MAX)
    fun zoomIn(current: Float): Float = clamp(current + STEP)
    fun zoomOut(current: Float): Float = clamp(current - STEP)
}

/**
 * Filtra y ordena en memoria los casos pendientes según los controles seleccionados en F2.1.
 * [municipalityOf] da el municipio de cada caso (por defecto, desde su código REPS).
 */
fun filterAndSortReviewQueue(
    cases: List<ReviewableCaseSummary>,
    filter: ReviewQueueFilter,
    municipalityOf: (ReviewableCaseSummary) -> String? = { municipalityFor(it.healthFacilityCode) },
    zone: ZoneId = ZoneId.systemDefault(),
): List<ReviewableCaseSummary> {
    val filtered = cases.filter { item ->
        item.status == CaseStatus.SUBMITTED &&
            (filter.healthFacility == null ||
                item.healthFacility.contains(filter.healthFacility, ignoreCase = true)) &&
            (filter.municipality == null || municipalityOf(item) == filter.municipality) &&
            (filter.predictedClass == null || item.predictedClass == filter.predictedClass) &&
            (filter.fitzpatrickGroup == null ||
                item.preliminaryFitzpatrick == filter.fitzpatrickGroup) &&
            withinDays(item.receivedAt, filter.receivedFrom, filter.receivedTo, zone)
    }

    return when (filter.sortBy) {
        ReviewQueueSort.PRIORITY ->
            filtered.sortedWith(
                compareByDescending<ReviewableCaseSummary> {
                    it.predictedClass == LesionClass.MALIGNANT
                }
                    .thenByDescending { it.classScores[LesionClass.MALIGNANT] }
                    .thenByDescending { it.receivedAt },
            )
        ReviewQueueSort.RECEIVED_DATE ->
            filtered.sortedByDescending { it.receivedAt }
    }
}

/**
 * Selecciona el siguiente caso pendiente tras guardar una revisión en F2.3:
 * prioriza primero dentro del filtro activo y, si ya no quedan en ese filtro, toma el más prioritario global.
 */
fun pickNextCaseForReview(
    remainingCases: List<ReviewableCaseSummary>,
    activeFilter: ReviewQueueFilter,
): ReviewableCaseSummary? =
    filterAndSortReviewQueue(remainingCases, activeFilter).firstOrNull()
        ?: filterAndSortReviewQueue(
            remainingCases,
            ReviewQueueFilter(sortBy = activeFilter.sortBy),
        ).firstOrNull()

/** Calcula los conteos de total, corregidos y confirmados para F2.4. */
fun summarizeReviewedHistory(reviews: List<ClinicalReview>): ReviewedHistoryStats {
    val corrected = reviews.count { it.outcome == ReviewOutcome.CORRECTED }
    return ReviewedHistoryStats(
        totalCount = reviews.size,
        correctedCount = corrected,
        confirmedCount = reviews.size - corrected,
    )
}

/** Formatea la línea de trazabilidad `App -> Especialista · Fitzpatrick` mostrada en F2.4. */
fun formatReviewComparisonSubtitle(review: ClinicalReview, text: TextResolver): String =
    if (review.outcome == ReviewOutcome.CONFIRMED) {
        text(R.string.review_comparison_confirmed, arrayOf(review.fitzpatrickGroup.code))
    } else {
        val originalLabel = text(review.predictedClass?.labelRes() ?: R.string.predicted_inconclusive, emptyArray())
        val finalLabel = text(review.finalLabel.labelRes(), emptyArray())
        text(R.string.review_comparison_corrected, arrayOf(originalLabel, finalLabel, review.fitzpatrickGroup.code))
    }

/**
 * Inicializa el formulario F2.2 preseleccionando la clase sugerida por el modelo,
 * pero exigiendo que el Especialista elija explícitamente el grupo Fitzpatrick.
 */
fun createInitialReviewDraft(caseSummary: ReviewableCaseSummary): ReviewDraft =
    ReviewDraft(
        caseId = caseSummary.caseId,
        selectedLabel = caseSummary.predictedClass ?: LesionClass.MALIGNANT,
        fitzpatrickGroup = null,
        comment = "",
        candidateForTraining = false,
        consentResearch = caseSummary.consentResearch,
    )

@Composable
fun BodyZone.displayLabel(): String = stringResource(labelRes())

@Composable
fun Evolution.displayLabel(): String = stringResource(labelRes())

@Composable
fun Sex.displayLabel(): String = stringResource(reviewLabelRes())

@Composable
fun LesionClass.displayLabel(): String = stringResource(labelRes())

/** Clase que predijo la app; null es no concluyente. */
@Composable
fun LesionClass?.predictionLabel(): String = stringResource(this?.labelRes() ?: R.string.predicted_inconclusive)

@Composable
fun formatApproximateAge(amount: Int, unit: EvolutionUnit): String =
    pluralStringResource(unit.pluralRes(), amount, amount)
/** Fecha ISO-8601 de la API → "16/12/2026" en la zona horaria del teléfono; si no se reconoce, se muestra tal cual. */
internal fun shortDateLabel(isoDateTime: String, zone: ZoneId = ZoneId.systemDefault()): String {
    runCatching { OffsetDateTime.parse(isoDateTime).atZoneSameInstant(zone).toLocalDate() }.getOrNull()?.let {
        return "%02d/%02d/%04d".format(it.dayOfMonth, it.monthValue, it.year)
    }
    val date = isoDateTime.take(10)
    val parts = date.split("-")
    return if (parts.size == 3 && parts[0].length == 4) "${parts[2]}/${parts[1]}/${parts[0]}" else date
}

/** Filtros de la pestaña Revisados (F2.4). Null o vacío en un campo significa "todos". */
internal data class ReviewedHistoryFilter(
    val dateRange: DateRange? = null,
    val municipality: String? = null,
    val facility: HealthFacility? = null,
    val finalLabel: LesionClass? = null,
    val outcome: ReviewOutcome? = null,
    val fitzpatrickGroup: FitzpatrickGroup? = null,
) {
    val activeCount: Int
        get() = listOfNotNull(
            dateRange,
            municipality,
            facility,
            finalLabel,
            outcome,
            fitzpatrickGroup,
        ).size
}

/** Revisión ubicada en el catálogo REPS: su sede y municipio, si se pudieron identificar. */
internal data class LocatedReview(
    val review: ClinicalReview,
    val facility: HealthFacility?,
    val municipality: String?,
)

/**
 * Ubica cada revisión en el catálogo REPS (reps_cauca.json). Primero por el nombre que guardó el
 * Promotor ("prestador — sede", o solo la sede); si no coincide, por el código REPS. El municipio
 * sale del código DANE (5 primeros dígitos del código de la sede).
 */
internal fun locateReviews(reviews: List<ClinicalReview>, catalog: List<HealthFacility>): List<LocatedReview> {
    val index = FacilityIndex(catalog)
    return reviews.map { review ->
        val facility = index.locate(review.healthFacility, review.healthFacilityCode)
        LocatedReview(review, facility, index.municipalityOf(facility, review.healthFacilityCode))
    }
}

/**
 * Busca sedes en el catálogo REPS: primero por el nombre guardado ("prestador — sede", o solo la
 * sede); si no coincide, por el código REPS. Se arma una vez y se reutiliza.
 */
internal class FacilityIndex(catalog: List<HealthFacility>) {
    private val byName = HashMap<String, HealthFacility>()
    private val byCode = catalog.filter { it.code != null }.associateBy { it.code!! }

    init {
        catalog.forEach { facility ->
            byName.putIfAbsent(normalizeForMatch("${facility.provider} — ${facility.site}"), facility)
            byName.putIfAbsent(normalizeForMatch(facility.site), facility)
        }
    }

    fun locate(name: String, code: String?): HealthFacility? =
        byName[normalizeForMatch(name)] ?: code?.trim()?.let(byCode::get)

    /** Municipio por el código DANE (5 primeros dígitos del código REPS de la sede). */
    fun municipalityOf(facility: HealthFacility?, code: String?): String? =
        municipalityFor(facility?.code ?: facility?.providerCode ?: code)
}

/** Casos por página en la Cola y Revisados, para no saturar la pantalla. */
internal const val CASES_PAGE_SIZE = 5

internal fun pageCount(total: Int, pageSize: Int = CASES_PAGE_SIZE): Int =
    if (total <= 0) 1 else (total + pageSize - 1) / pageSize

/** Elementos de la página [page] (desde 0); una página fuera de rango se ajusta a la última. */
internal fun <T> pageOf(items: List<T>, page: Int, pageSize: Int = CASES_PAGE_SIZE): List<T> {
    val safePage = page.coerceIn(0, pageCount(items.size, pageSize) - 1)
    return items.drop(safePage * pageSize).take(pageSize)
}

/** ¿La fecha ISO cae entre [from] y [to] (días locales en [zone], ambos incluidos)? */
private fun withinDays(isoDateTime: String, from: LocalDate?, to: LocalDate?, zone: ZoneId): Boolean {
    if (from == null && to == null) return true
    val day = reviewedLocalDate(isoDateTime, zone) ?: return false
    return (from == null || !day.isBefore(from)) && (to == null || !day.isAfter(to))
}

/**
 * Nombre corto de la sede: en el REPS el nombre de la sede suele repetir al inicio el del
 * prestador ("E.S.E. CENTRO 2 … UNIDAD DE ATENCION EN SALUD LA SIERRA"); se quita ese prefijo.
 */
internal fun shortSiteName(facility: HealthFacility): String =
    // Se calcula una vez por sede: se usa en cada tarjeta y en los filtros al desplazar la lista.
    shortSiteNames.getOrPut(facility) { computeShortSiteName(facility) }

private val shortSiteNames = ConcurrentHashMap<HealthFacility, String>()

private fun computeShortSiteName(facility: HealthFacility): String {
    val site = facility.site.trim()
    // Solo letras y números: el REPS escribe "E.S.E." en un campo y "E.S.E" en el otro.
    val provider = normalizeForMatch(facility.provider).filter { it.isLetterOrDigit() }
    if (provider.isEmpty()) return site
    var matched = 0
    for ((index, char) in site.withIndex()) {
        val plain = foldChar(char)
        if (!plain.isLetterOrDigit()) continue
        if (plain != provider[matched]) return site
        matched++
        if (matched == provider.length) {
            return site.substring(index + 1).trim(' ', '-', '—', '–', ',', '.').ifEmpty { site }
        }
    }
    return site
}

/** Municipio de una sede del catálogo, a partir de su código REPS. */
internal fun facilityMunicipality(facility: HealthFacility): String? =
    municipalityFor(facility.code ?: facility.providerCode)

/** Texto de la sede en la tarjeta: "Municipio · sede"; sin ubicar, el nombre tal como se guardó. */
internal fun LocatedReview.facilityLabel(): String =
    facility?.let { listOfNotNull(municipality, shortSiteName(it)).joinToString(" · ") }
        ?: review.healthFacility

/** Cuántos casos muestra la lista de Revisados (los más recientes). */
internal const val REVIEWED_LIST_LIMIT = 5

/** Las [limit] revisiones más recientes por fecha de revisión; las de fecha ilegible van al final. */
internal fun mostRecentReviews(reviews: List<LocatedReview>, limit: Int): List<LocatedReview> =
    reviews
        .sortedByDescending { runCatching { OffsetDateTime.parse(it.review.reviewedAt).toInstant() }.getOrNull() }
        .take(limit)

/** Municipios presentes en el catálogo REPS, en orden alfabético. */
internal fun catalogMunicipalities(catalog: List<HealthFacility>): List<String> =
    catalog.mapNotNull { municipalityFor(it.code ?: it.providerCode) }.distinct().sortedWith(SpanishOrder)

/** Sedes del catálogo en [municipality] (todas si es null), en orden alfabético. */
internal fun catalogFacilities(catalog: List<HealthFacility>, municipality: String?): List<HealthFacility> =
    catalog
        .filter { municipality == null || facilityMunicipality(it) == municipality }
        .sortedWith(compareBy(SpanishOrder) { shortSiteName(it) })

/**
 * Aplica los filtros de Revisados. La fecha de revisión se compara como día local en [zone];
 * una revisión con fecha ilegible queda fuera solo cuando hay un rango de fechas activo.
 */
internal fun filterReviewedHistory(
    reviews: List<LocatedReview>,
    filter: ReviewedHistoryFilter,
    zone: ZoneId = ZoneId.systemDefault(),
): List<LocatedReview> =
    reviews.filter { located ->
        val review = located.review
        (filter.municipality == null || located.municipality == filter.municipality) &&
            (filter.facility == null || located.facility == filter.facility) &&
            (filter.finalLabel == null || review.finalLabel == filter.finalLabel) &&
            (filter.outcome == null || review.outcome == filter.outcome) &&
            (filter.fitzpatrickGroup == null || review.fitzpatrickGroup == filter.fitzpatrickGroup) &&
            (filter.dateRange == null || reviewedLocalDate(review.reviewedAt, zone)?.let { day ->
                !day.isBefore(filter.dateRange.from) && !day.isAfter(filter.dateRange.to)
            } == true)
    }

private val SpanishOrder: Comparator<String> = Collator.getInstance(Locale.forLanguageTag("es-CO")).let { collator ->
    Comparator { a, b -> collator.compare(a, b) }
}

private val CombiningMarks = Regex("\\p{Mn}+")
private val Spaces = Regex("\\s+")

/** Minúsculas, sin tildes, guiones unificados y espacios simples: para comparar nombres. */
private fun normalizeForMatch(value: String): String =
    CombiningMarks.replace(Normalizer.normalize(value, Normalizer.Form.NFD), "")
        .replace('—', '-')
        .replace('–', '-')
        .let { Spaces.replace(it, " ") }
        .trim()
        .lowercase(Locale.ROOT)

/** Una letra en minúscula y sin tilde ("Á" → 'a'), sin crear cadenas ni expresiones. */
private fun foldChar(char: Char): Char {
    val lower = char.lowercaseChar()
    return when (lower) {
        'á', 'à', 'ä', 'â' -> 'a'
        'é', 'è', 'ë', 'ê' -> 'e'
        'í', 'ì', 'ï', 'î' -> 'i'
        'ó', 'ò', 'ö', 'ô' -> 'o'
        'ú', 'ù', 'ü', 'û' -> 'u'
        'ñ' -> 'n'
        else -> lower
    }
}

private fun reviewedLocalDate(isoDateTime: String, zone: ZoneId): LocalDate? =
    runCatching { OffsetDateTime.parse(isoDateTime).atZoneSameInstant(zone).toLocalDate() }.getOrNull()
        ?: runCatching { LocalDate.parse(isoDateTime.take(10)) }.getOrNull()
