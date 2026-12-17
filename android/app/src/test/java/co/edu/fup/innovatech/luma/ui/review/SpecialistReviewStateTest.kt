package co.edu.fup.innovatech.luma.ui.review

import co.edu.fup.innovatech.luma.ui.i18n.TextResolver
import co.edu.fup.innovatech.luma.testing.AppStrings
import co.edu.fup.innovatech.luma.domain.model.BodyZone
import co.edu.fup.innovatech.luma.domain.model.CaseStatus
import co.edu.fup.innovatech.luma.domain.model.ClassScores
import co.edu.fup.innovatech.luma.domain.model.ClinicalReview
import co.edu.fup.innovatech.luma.domain.model.Evolution
import co.edu.fup.innovatech.luma.domain.model.FitzpatrickGroup
import co.edu.fup.innovatech.luma.domain.model.LesionClass
import co.edu.fup.innovatech.luma.domain.model.ReviewOutcome
import co.edu.fup.innovatech.luma.domain.model.ReviewQueueFilter
import co.edu.fup.innovatech.luma.domain.model.ReviewQueueSort
import co.edu.fup.innovatech.luma.domain.model.ReviewableCaseSummary
import co.edu.fup.innovatech.luma.domain.model.Sex
import co.edu.fup.innovatech.luma.domain.model.SuggestedAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpecialistReviewStateTest {
    private val caseElTamboHigh = sampleCase(
        id = "11111111-1111-4111-8111-111111111111",
        facility = "Puesto de salud El Tambo · Cauca",
        predicted = LesionClass.MALIGNANT,
        malignantScore = 0.78f,
        fitzpatrick = FitzpatrickGroup.V_VI,
        receivedAt = "2026-11-25T10:00:00Z",
    )
    private val casePiendamoMedium = sampleCase(
        id = "22222222-2222-4222-8222-222222222222",
        facility = "ESE Piendamó",
        predicted = LesionClass.MALIGNANT,
        malignantScore = 0.66f,
        fitzpatrick = FitzpatrickGroup.V_VI,
        receivedAt = "2026-11-26T09:00:00Z",
    )
    private val caseTimbioBenign = sampleCase(
        id = "33333333-3333-4333-8333-333333333333",
        facility = "Hospital Timbío",
        predicted = LesionClass.BENIGN,
        malignantScore = 0.09f,
        fitzpatrick = FitzpatrickGroup.III_IV,
        receivedAt = "2026-11-27T08:00:00Z",
    )
    private val caseAlreadyReviewed = sampleCase(
        id = "44444444-4444-4444-8444-444444444444",
        facility = "Puesto de salud El Tambo · Cauca",
        predicted = LesionClass.MALIGNANT,
        malignantScore = 0.91f,
        fitzpatrick = FitzpatrickGroup.I_II,
        receivedAt = "2026-11-28T08:00:00Z",
        status = CaseStatus.REVIEWED,
    )

    @Test
    fun prioritySortPlacesHighestMalignantFirstAndExcludesReviewed() {
        val result = filterAndSortReviewQueue(
            cases = listOf(caseTimbioBenign, casePiendamoMedium, caseElTamboHigh, caseAlreadyReviewed),
            filter = ReviewQueueFilter(sortBy = ReviewQueueSort.PRIORITY),
        )
        assertEquals(
            listOf(caseElTamboHigh.caseId, casePiendamoMedium.caseId, caseTimbioBenign.caseId),
            result.map { it.caseId },
        )
    }

    @Test
    fun filtersByMunicipalitySubstringPredictedClassAndFitzpatrick() {
        val result = filterAndSortReviewQueue(
            cases = listOf(caseElTamboHigh, casePiendamoMedium, caseTimbioBenign),
            filter = ReviewQueueFilter(
                healthFacility = "El Tambo",
                predictedClass = LesionClass.MALIGNANT,
                fitzpatrickGroup = FitzpatrickGroup.V_VI,
            ),
        )
        assertEquals(listOf(caseElTamboHigh.caseId), result.map { it.caseId })
    }

    @Test
    fun initialDraftPreselectsPredictionAndRequiresFitzpatrickChoice() {
        val draft = createInitialReviewDraft(caseElTamboHigh)
        assertEquals(LesionClass.MALIGNANT, draft.selectedLabel)
        assertNull(draft.fitzpatrickGroup)
        assertFalse(draft.canSubmit)
        assertNull(draft.suggestedAction)
        val withFitzpatrick = draft.copy(fitzpatrickGroup = FitzpatrickGroup.V_VI)
        assertFalse(withFitzpatrick.canSubmit)
        assertTrue(
            withFitzpatrick.copy(suggestedAction = SuggestedAction.NO_CONSULTATION_NEEDED).canSubmit,
        )
    }

    @Test
    fun zoomClampsBetweenMinAndMax() {
        assertEquals(1.0f, LesionPhotoZoom.zoomOut(1.0f), 0.001f)
        assertEquals(1.5f, LesionPhotoZoom.zoomIn(1.0f), 0.001f)
        assertEquals(3.0f, LesionPhotoZoom.zoomIn(3.0f), 0.001f)
    }

    @Test
    fun pickNextCasePrefersActiveFilterAndFallsBackToGlobalPriority() {
        val filterTimbio = ReviewQueueFilter(healthFacility = "Timbío")
        val matchingFilter = pickNextCaseForReview(
            remainingCases = listOf(casePiendamoMedium, caseTimbioBenign),
            activeFilter = filterTimbio,
        )
        assertEquals(caseTimbioBenign.caseId, matchingFilter?.caseId)

        val fallbackGlobal = pickNextCaseForReview(
            remainingCases = listOf(casePiendamoMedium),
            activeFilter = filterTimbio,
        )
        assertEquals(casePiendamoMedium.caseId, fallbackGlobal?.caseId)
        assertNull(pickNextCaseForReview(emptyList(), filterTimbio))
    }

    @Test
    fun summarizeReviewedHistoryAndFormatSubtitleMatchAuditCopy() {
        val confirmed = ClinicalReview(
            reviewId = "aaaa1111-1111-4111-8111-111111111111",
            caseId = caseTimbioBenign.caseId,
            reviewerUserId = "bbbb2222-2222-4222-8222-222222222222",
            healthFacility = "Hospital Timbío",
            predictedClass = LesionClass.BENIGN,
            finalLabel = LesionClass.BENIGN,
            fitzpatrickGroup = FitzpatrickGroup.III_IV,
            outcome = ReviewOutcome.CONFIRMED,
            comment = null,
            candidateForTraining = false,
            reviewedAt = "2026-12-09T16:00:00Z",
        )
        val correctedFromBenign = confirmed.copy(
            reviewId = "cccc3333-3333-4333-8333-333333333333",
            caseId = caseElTamboHigh.caseId,
            healthFacility = "El Tambo",
            predictedClass = LesionClass.BENIGN,
            finalLabel = LesionClass.MALIGNANT,
            fitzpatrickGroup = FitzpatrickGroup.V_VI,
            outcome = ReviewOutcome.CORRECTED,
        )
        val correctedFromInconclusive = confirmed.copy(
            reviewId = "dddd4444-4444-4444-8444-444444444444",
            predictedClass = null,
            finalLabel = LesionClass.NON_NEOPLASTIC,
            fitzpatrickGroup = FitzpatrickGroup.I_II,
            outcome = ReviewOutcome.CORRECTED,
        )

        val stats = summarizeReviewedHistory(
            listOf(confirmed, correctedFromBenign, correctedFromInconclusive),
        )
        assertEquals(3, stats.totalCount)
        assertEquals(2, stats.correctedCount)
        assertEquals(1, stats.confirmedCount)

        val es: TextResolver = { id, args -> AppStrings.spanish.get(id, *args) }
        val en: TextResolver = { id, args -> AppStrings.english.get(id, *args) }
        assertEquals(
            "Confirmó la predicción · Fitzpatrick III–IV",
            formatReviewComparisonSubtitle(confirmed, es),
        )
        assertEquals(
            "App: Benigno → Maligno · Fitzpatrick V–VI",
            formatReviewComparisonSubtitle(correctedFromBenign, es),
        )
        assertEquals(
            "App: No concluyente → No neoplásico · Fitzpatrick I–II",
            formatReviewComparisonSubtitle(correctedFromInconclusive, es),
        )
        assertEquals(
            "App: Benign → Malignant · Fitzpatrick V–VI",
            formatReviewComparisonSubtitle(correctedFromBenign, en),
        )
    }

    @Test
    fun specialistProfileCountsQueueAndOnlyOwnReviews() {
        val me = "BBBB2222-2222-4222-8222-222222222222"
        val mineConfirmed = ClinicalReview(
            reviewId = "aaaa1111-1111-4111-8111-111111111111",
            caseId = caseTimbioBenign.caseId,
            reviewerUserId = me.lowercase(),
            healthFacility = "Hospital Timbío",
            predictedClass = LesionClass.BENIGN,
            finalLabel = LesionClass.BENIGN,
            fitzpatrickGroup = FitzpatrickGroup.III_IV,
            outcome = ReviewOutcome.CONFIRMED,
            comment = null,
            candidateForTraining = true,
            reviewedAt = "2026-12-09T16:00:00Z",
        )
        val mineCorrected = mineConfirmed.copy(
            reviewId = "cccc3333-3333-4333-8333-333333333333",
            finalLabel = LesionClass.MALIGNANT,
            outcome = ReviewOutcome.CORRECTED,
            candidateForTraining = false,
            reviewedAt = "2026-12-14T08:00:00Z",
        )
        val otherReviewer = mineConfirmed.copy(
            reviewId = "dddd4444-4444-4444-8444-444444444444",
            reviewerUserId = "eeee5555-5555-4555-8555-555555555555",
            reviewedAt = "2026-12-15T08:00:00Z",
        )

        val stats = summarizeSpecialistProfile(
            reviewerUserId = me,
            queueState = ReviewQueueUiState.Ready(listOf(caseElTamboHigh, casePiendamoMedium, caseTimbioBenign)),
            historyState = ReviewedHistoryUiState.Ready(listOf(mineConfirmed, mineCorrected, otherReviewer)),
        )
        assertEquals(3, stats.pendingCount)
        assertEquals(2, stats.priorityCount)
        assertEquals(2, stats.reviewedCount)
        assertEquals(1, stats.confirmedCount)
        assertEquals(1, stats.trainingCandidates)
        assertEquals("2026-12-14T08:00:00Z", stats.lastReviewedAt)
        val es: TextResolver = { id, args -> AppStrings.spanish.get(id, *args) }
        assertEquals("1 de 2 (50 %)", agreementLabel(stats.confirmedCount, stats.reviewedCount, es))
        assertEquals(
            "1 of 2 (50%)",
            agreementLabel(stats.confirmedCount, stats.reviewedCount) { id, args -> AppStrings.english.get(id, *args) },
        )

        val unknown = summarizeSpecialistProfile(me, ReviewQueueUiState.Loading, ReviewedHistoryUiState.ServiceNotConnected)
        assertNull(unknown.pendingCount)
        assertNull(unknown.reviewedCount)
        assertEquals("—", agreementLabel(unknown.confirmedCount, unknown.reviewedCount, es))
        assertEquals("Sin revisiones", agreementLabel(0, 0, es))
    }

    @Test
    fun reviewedHistoryFiltersUseRepsCatalogForFacilityAndMunicipality() {
        val popayanSite = co.edu.fup.innovatech.luma.data.local.HealthFacility(
            code = "190010754701",
            providerCode = "1900107547",
            provider = "EMPRESA SOCIAL DEL ESTADO POPAYAN E.S.E.",
            site = "CENTRO DE SALUD LOMA DE LA VIRGEN",
        )
        val elTamboSite = co.edu.fup.innovatech.luma.data.local.HealthFacility(
            code = "192560001001",
            providerCode = "1925600010",
            provider = "EMPRESA SOCIAL DEL ESTADO CENTRO 2 E.S.E.",
            site = "PUESTO DE SALUD EL TAMBO",
        )
        val catalog = listOf(popayanSite, elTamboSite)
        val base = ClinicalReview(
            reviewId = "r1",
            caseId = "a9d3c0de-1111-4111-8111-111111111111",
            reviewerUserId = "u1",
            // Nombre como lo guarda el Promotor al elegir la sede del catálogo.
            healthFacility = "EMPRESA SOCIAL DEL ESTADO POPAYÁN E.S.E. — CENTRO DE SALUD LOMA DE LA VIRGEN",
            predictedClass = LesionClass.BENIGN,
            finalLabel = LesionClass.BENIGN,
            fitzpatrickGroup = FitzpatrickGroup.III_IV,
            outcome = ReviewOutcome.CONFIRMED,
            comment = null,
            candidateForTraining = false,
            // 04:00 UTC del 10/12 es todavía 9/12 en Bogotá (UTC-5).
            reviewedAt = "2026-12-10T04:00:00Z",
        )
        // Nombre escrito distinto: se ubica por el código REPS.
        val corrected = base.copy(
            reviewId = "r2",
            caseId = "3247beef-2222-4222-8222-222222222222",
            healthFacility = "Puesto El Tambo",
            healthFacilityCode = "192560001001",
            finalLabel = LesionClass.MALIGNANT,
            fitzpatrickGroup = FitzpatrickGroup.V_VI,
            outcome = ReviewOutcome.CORRECTED,
            comment = "Lesión asimétrica",
            reviewedAt = "2026-12-15T15:00:00Z",
        )
        val located = locateReviews(listOf(base, corrected), catalog)
        assertEquals(listOf(popayanSite, elTamboSite), located.map { it.facility })
        assertEquals(listOf("Popayán", "El Tambo"), located.map { it.municipality })

        val bogota = java.time.ZoneId.of("America/Bogota")
        fun ids(filter: ReviewedHistoryFilter) = filterReviewedHistory(located, filter, bogota).map { it.review.reviewId }

        assertEquals(listOf("r1", "r2"), ids(ReviewedHistoryFilter()))
        assertEquals(listOf("r2"), ids(ReviewedHistoryFilter(outcome = ReviewOutcome.CORRECTED)))
        assertEquals(listOf("r1"), ids(ReviewedHistoryFilter(municipality = "Popayán")))
        assertEquals(listOf("r2"), ids(ReviewedHistoryFilter(facility = elTamboSite)))
        assertEquals(listOf("r2"), ids(ReviewedHistoryFilter(finalLabel = LesionClass.MALIGNANT)))
        assertEquals(listOf("r1"), ids(ReviewedHistoryFilter(fitzpatrickGroup = FitzpatrickGroup.III_IV)))

        val day9 = java.time.LocalDate.of(2026, 12, 9)
        assertEquals(
            listOf("r1"),
            ids(ReviewedHistoryFilter(dateRange = co.edu.fup.innovatech.luma.ui.admin.DateRange(day9, day9))),
        )
        val week = co.edu.fup.innovatech.luma.ui.admin.DateRange(day9.plusDays(1), day9.plusDays(7))
        assertEquals(listOf("r2"), ids(ReviewedHistoryFilter(dateRange = week)))
        assertEquals(emptyList<String>(), ids(ReviewedHistoryFilter(dateRange = week, outcome = ReviewOutcome.CONFIRMED)))
        assertEquals(2, ReviewedHistoryFilter(dateRange = week, outcome = ReviewOutcome.CONFIRMED).activeCount)

        // Lista de Revisados: solo las más recientes, primero la última revisada.
        val many = (1..7).map { day ->
            LocatedReview(base.copy(reviewId = "d$day", reviewedAt = "2026-12-%02dT12:00:00Z".format(day)), null, null)
        }.shuffled(java.util.Random(7))
        assertEquals(listOf("d7", "d6", "d5", "d4", "d3"), mostRecentReviews(many, 5).map { it.review.reviewId })

        assertEquals(listOf("El Tambo", "Popayán"), catalogMunicipalities(catalog))
        assertEquals(listOf(elTamboSite), catalogFacilities(catalog, "El Tambo"))

        val laSierra = co.edu.fup.innovatech.luma.data.local.HealthFacility(
            code = "193920002301",
            providerCode = "1939200023",
            provider = "EMPRESA SOCIAL DEL ESTADO CENTRO 2 E.S.E.",
            site = "EMPRESA SOCIAL DEL ESTADO CENTRO 2 E.S.E. UNIDAD DE ATENCION EN SALUD LA SIERRA",
        )
        assertEquals("UNIDAD DE ATENCION EN SALUD LA SIERRA", shortSiteName(laSierra))
        assertEquals("CENTRO DE SALUD LOMA DE LA VIRGEN", shortSiteName(popayanSite))
        // El prestador termina en "E.S.E." y la sede lo repite como "E.S.E".
        assertEquals(
            "UNIDAD DE ATENCION EN SALUD SURORIENTE",
            shortSiteName(
                popayanSite.copy(site = "EMPRESA SOCIAL DEL ESTADO POPAYAN E.S.E  UNIDAD DE ATENCION EN SALUD SURORIENTE"),
            ),
        )
        assertEquals("Casa Rosada", shortSiteName(popayanSite.copy(site = "Casa Rosada")))
        assertEquals("Popayán · CENTRO DE SALUD LOMA DE LA VIRGEN", located.first().facilityLabel())
        assertEquals(
            "La Sierra · UNIDAD DE ATENCION EN SALUD LA SIERRA",
            locateReviews(listOf(base.copy(healthFacility = "x", healthFacilityCode = "193920002301")), listOf(laSierra))
                .single().facilityLabel(),
        )
    }

    @Test
    fun queueFiltersByMunicipalityAndDateAndShowsMostRecentFirst() {
        val elTambo = caseElTamboHigh.copy(healthFacilityCode = "192560001001")
        val timbio = caseTimbioBenign.copy(healthFacilityCode = "198070001001")
        val piendamo = casePiendamoMedium.copy(healthFacilityCode = "195480001001")
        val all = listOf(elTambo, piendamo, timbio)
        val bogota = java.time.ZoneId.of("America/Bogota")

        // Por defecto: del más reciente (27/11) al más antiguo (25/11).
        assertEquals(
            listOf(timbio.caseId, piendamo.caseId, elTambo.caseId),
            filterAndSortReviewQueue(all, ReviewQueueFilter(), zone = bogota).map { it.caseId },
        )
        assertEquals(
            listOf(elTambo.caseId),
            filterAndSortReviewQueue(all, ReviewQueueFilter(municipality = "El Tambo"), zone = bogota).map { it.caseId },
        )
        val day26 = java.time.LocalDate.of(2026, 11, 26)
        assertEquals(
            listOf(timbio.caseId, piendamo.caseId),
            filterAndSortReviewQueue(all, ReviewQueueFilter(receivedFrom = day26, receivedTo = day26.plusDays(1)), zone = bogota)
                .map { it.caseId },
        )
    }

    @Test
    fun pagingShowsFiveAtATime() {
        val items = (1..12).toList()
        assertEquals(3, pageCount(items.size))
        assertEquals(1, pageCount(0))
        assertEquals(listOf(1, 2, 3, 4, 5), pageOf(items, 0))
        assertEquals(listOf(6, 7, 8, 9, 10), pageOf(items, 1))
        assertEquals(listOf(11, 12), pageOf(items, 2))
        // Una página fuera de rango (p. ej. tras revisar casos) se ajusta a la última.
        assertEquals(listOf(11, 12), pageOf(items, 9))
    }

    private fun sampleCase(
        id: String,
        facility: String,
        predicted: LesionClass?,
        malignantScore: Float,
        fitzpatrick: FitzpatrickGroup?,
        receivedAt: String,
        status: CaseStatus = CaseStatus.SUBMITTED,
    ): ReviewableCaseSummary {
        val remaining = (1.0f - malignantScore).coerceAtLeast(0f)
        return ReviewableCaseSummary(
            caseId = id,
            healthFacility = facility,
            bodyZone = BodyZone.LEFT_ARM,
            evolution = Evolution.FROM_1_TO_6_MONTHS,
            approxAge = 48,
            sex = Sex.FEMALE,
            consentResearch = true,
            imageAvailable = true,
            modelVersion = "model_b_v1.3",
            predictedClass = predicted,
            classScores = ClassScores(
                mapOf(
                    LesionClass.MALIGNANT to malignantScore,
                    LesionClass.BENIGN to remaining * 0.7f,
                    LesionClass.NON_NEOPLASTIC to remaining * 0.3f,
                ),
            ),
            preliminaryFitzpatrick = fitzpatrick,
            status = status,
            capturedAt = receivedAt,
            receivedAt = receivedAt,
        )
    }
}