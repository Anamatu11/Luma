package co.edu.fup.innovatech.luma.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClinicalReviewTest {
    private val sampleCaseId = "550e8400-e29b-41d4-a716-446655440000"

    @Test
    fun draftCannotSubmitWithoutFitzpatrickGroup() {
        val incomplete = ReviewDraft(
            caseId = sampleCaseId,
            selectedLabel = LesionClass.MALIGNANT,
            fitzpatrickGroup = null,
        )
        assertFalse(incomplete.canSubmit)
        assertFalse(incomplete.candidateForTraining)

        val withoutAction = incomplete.copy(fitzpatrickGroup = FitzpatrickGroup.V_VI)
        assertFalse(withoutAction.canSubmit)

        val ready = withoutAction.copy(suggestedAction = SuggestedAction.PRIORITY_MEDICAL_EVALUATION)
        assertTrue(ready.canSubmit)
    }

    @Test
    fun draftBlocksTrainingCandidateWhenResearchConsentIsFalse() {
        val blocked = ReviewDraft(
            caseId = sampleCaseId,
            selectedLabel = LesionClass.MALIGNANT,
            fitzpatrickGroup = FitzpatrickGroup.V_VI,
            suggestedAction = SuggestedAction.NON_URGENT_MEDICAL_EVALUATION,
            candidateForTraining = true,
            consentResearch = false,
        )
        assertFalse(blocked.canMarkAsTrainingCandidate)
        assertFalse(blocked.canSubmit)

        val allowed = blocked.copy(consentResearch = true)
        assertTrue(allowed.canMarkAsTrainingCandidate)
        assertTrue(allowed.canSubmit)
    }

    @Test
    fun draftRejectsInvalidUuidOrOversizedComment() {
        val badId = ReviewDraft(
            caseId = "case-0412",
            selectedLabel = LesionClass.BENIGN,
            fitzpatrickGroup = FitzpatrickGroup.III_IV,
        )
        assertFalse(badId.canSubmit)

        val tooLong = ReviewDraft(
            caseId = sampleCaseId,
            selectedLabel = LesionClass.BENIGN,
            fitzpatrickGroup = FitzpatrickGroup.III_IV,
            comment = "x".repeat(ReviewDraft.MAX_COMMENT_LENGTH + 1),
        )
        assertFalse(tooLong.canSubmit)
    }

    @Test
    fun computeReviewOutcomeDistinguishesConfirmedAndCorrected() {
        assertEquals(
            ReviewOutcome.CONFIRMED,
            computeReviewOutcome(
                predictedClass = LesionClass.MALIGNANT,
                finalLabel = LesionClass.MALIGNANT,
            ),
        )
        assertEquals(
            ReviewOutcome.CORRECTED,
            computeReviewOutcome(
                predictedClass = LesionClass.BENIGN,
                finalLabel = LesionClass.MALIGNANT,
            ),
        )
        assertEquals(
            ReviewOutcome.CORRECTED,
            computeReviewOutcome(
                predictedClass = null,
                finalLabel = LesionClass.MALIGNANT,
            ),
        )
    }
}