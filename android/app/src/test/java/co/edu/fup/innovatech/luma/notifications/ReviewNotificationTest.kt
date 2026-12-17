package co.edu.fup.innovatech.luma.notifications

import co.edu.fup.innovatech.luma.testing.AppStrings
import co.edu.fup.innovatech.luma.data.remote.PromoterCaseStatus
import co.edu.fup.innovatech.luma.data.remote.PromoterCaseSummary
import co.edu.fup.innovatech.luma.domain.model.SuggestedAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewNotificationTest {
    private val pending = case("11111111-aaaa", PromoterCaseStatus.SUBMITTED)
    private val reviewedOld = case("22222222-bbbb", PromoterCaseStatus.REVIEWED, SuggestedAction.NO_CONSULTATION_NEEDED)
    private val reviewedNew = case("33333333-cccc", PromoterCaseStatus.REVIEWED, SuggestedAction.PRIORITY_MEDICAL_EVALUATION)

    @Test
    fun firstCheckOnlyRemembersExistingReviewsWithoutNotifying() {
        val diff = diffReviewedCases(listOf(pending, reviewedOld), seenReviewedIds = null)
        assertTrue(diff.newlyReviewed.isEmpty())
        assertEquals(setOf(reviewedOld.id), diff.seenReviewedIds)
    }

    @Test
    fun laterChecksNotifyOnlyCasesReviewedSinceLastTime() {
        val diff = diffReviewedCases(listOf(pending, reviewedOld, reviewedNew), setOf(reviewedOld.id))
        assertEquals(listOf(reviewedNew), diff.newlyReviewed)
        assertEquals(setOf(reviewedOld.id, reviewedNew.id), diff.seenReviewedIds)

        val again = diffReviewedCases(listOf(pending, reviewedOld, reviewedNew), diff.seenReviewedIds)
        assertTrue(again.newlyReviewed.isEmpty())
    }

    @Test
    fun pendingCasesNeverNotify() {
        val diff = diffReviewedCases(listOf(pending), emptySet())
        assertTrue(diff.newlyReviewed.isEmpty())
    }

    @Test
    fun notificationLineUsesLocalNameOrCaseCode() {
        val es: (Int, Array<out Any>) -> String = { id, args -> AppStrings.spanish.get(id, *args) }
        assertEquals(
            "María Yule: Valoración médica prioritaria",
            reviewNotificationLine(reviewedNew, "María Yule", es),
        )
        assertEquals(
            "Caso 22222222: Sin hallazgos que requieran consulta",
            reviewNotificationLine(reviewedOld, null, es),
        )
    }

    @Test
    fun notificationLineIsTranslatedToEnglish() {
        val en: (Int, Array<out Any>) -> String = { id, args -> AppStrings.english.get(id, *args) }
        assertEquals(
            "Case 22222222: No findings requiring a visit",
            reviewNotificationLine(reviewedOld, null, en),
        )
    }

    private fun case(id: String, status: PromoterCaseStatus, action: SuggestedAction? = null) =
        PromoterCaseSummary(
            id = id,
            healthFacility = "Puesto de salud",
            bodyZone = "TRUNK",
            predictedClass = null,
            status = status,
            capturedAt = "2026-12-16T10:00:00Z",
            imageAvailable = true,
            suggestedAction = action,
        )
}
