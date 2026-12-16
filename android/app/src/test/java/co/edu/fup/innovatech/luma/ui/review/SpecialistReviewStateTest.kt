package co.edu.fup.innovatech.luma.ui.review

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

        assertEquals(
            "Confirmó la predicción · Fitzpatrick III–IV",
            formatReviewComparisonSubtitle(confirmed),
        )
        assertEquals(
            "App: Benigno → Maligno · Fitzpatrick V–VI",
            formatReviewComparisonSubtitle(correctedFromBenign),
        )
        assertEquals(
            "App: No concluyente → No neoplásico · Fitzpatrick I–II",
            formatReviewComparisonSubtitle(correctedFromInconclusive),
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
        assertEquals("1 de 2 (50 %)", agreementLabel(stats.confirmedCount, stats.reviewedCount))

        val unknown = summarizeSpecialistProfile(me, ReviewQueueUiState.Loading, ReviewedHistoryUiState.ServiceNotConnected)
        assertNull(unknown.pendingCount)
        assertNull(unknown.reviewedCount)
        assertEquals("—", agreementLabel(unknown.confirmedCount, unknown.reviewedCount))
        assertEquals("Sin revisiones", agreementLabel(0, 0))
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