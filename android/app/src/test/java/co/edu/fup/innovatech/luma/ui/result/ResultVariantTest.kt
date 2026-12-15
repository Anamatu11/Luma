package co.edu.fup.innovatech.luma.ui.result

import co.edu.fup.innovatech.luma.domain.model.ClassScores
import co.edu.fup.innovatech.luma.domain.model.Classification
import co.edu.fup.innovatech.luma.domain.model.LesionClass
import org.junit.Assert.assertEquals
import org.junit.Test

class ResultVariantTest {
    private val scores = ClassScores(
        mapOf(
            LesionClass.MALIGNANT to 0.2f,
            LesionClass.BENIGN to 0.5f,
            LesionClass.NON_NEOPLASTIC to 0.3f,
        ),
    )

    @Test
    fun malignantIsVariantA() {
        assertEquals(
            ResultVariant.A_MALIGNANT_ALERT,
            Classification.Conclusive(LesionClass.MALIGNANT, scores).toResultVariant(),
        )
    }

    @Test
    fun benignAndNonNeoplasticAreVariantB() {
        assertEquals(
            ResultVariant.B_NO_ALERT,
            Classification.Conclusive(LesionClass.BENIGN, scores).toResultVariant(),
        )
        assertEquals(
            ResultVariant.B_NO_ALERT,
            Classification.Conclusive(LesionClass.NON_NEOPLASTIC, scores).toResultVariant(),
        )
    }

    @Test
    fun inconclusiveIsVariantC() {
        assertEquals(ResultVariant.C_INCONCLUSIVE, Classification.Inconclusive(scores).toResultVariant())
    }
}
