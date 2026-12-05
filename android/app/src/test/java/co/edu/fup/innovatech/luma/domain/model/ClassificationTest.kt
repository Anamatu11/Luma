package co.edu.fup.innovatech.luma.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ClassificationTest {
    private val scores = ClassScores(
        mapOf(
            LesionClass.MALIGNANT to 0.40f,
            LesionClass.BENIGN to 0.35f,
            LesionClass.NON_NEOPLASTIC to 0.25f,
        ),
    )

    @Test
    fun inconclusiveKeepsTheScoresOfAllThreeClasses() {
        val result: Classification = Classification.Inconclusive(scores)
        assertEquals(0.40f, result.scores[LesionClass.MALIGNANT])
        assertEquals(0.35f, result.scores[LesionClass.BENIGN])
        assertEquals(0.25f, result.scores[LesionClass.NON_NEOPLASTIC])
    }

    @Test
    fun conclusiveKeepsLesionAndScores() {
        val result = Classification.Conclusive(LesionClass.MALIGNANT, scores)
        assertEquals(LesionClass.MALIGNANT, result.lesion)
        assertEquals(scores, result.scores)
    }

    @Test
    fun scoresRequireAllThreeClasses() {
        assertThrows(IllegalArgumentException::class.java) {
            ClassScores(mapOf(LesionClass.MALIGNANT to 0.6f, LesionClass.BENIGN to 0.4f))
        }
    }

    @Test
    fun scoresMustBeBetweenZeroAndOne() {
        listOf(-0.1f, 1.1f, Float.NaN).forEach { invalid ->
            assertThrows(IllegalArgumentException::class.java) {
                ClassScores(
                    mapOf(
                        LesionClass.MALIGNANT to invalid,
                        LesionClass.BENIGN to 0.5f,
                        LesionClass.NON_NEOPLASTIC to 0.5f,
                    ),
                )
            }
        }
    }
}
