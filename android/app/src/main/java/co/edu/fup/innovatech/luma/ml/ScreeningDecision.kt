package co.edu.fup.innovatech.luma.ml

import co.edu.fup.innovatech.luma.domain.model.ClassScores
import co.edu.fup.innovatech.luma.domain.model.Classification
import co.edu.fup.innovatech.luma.domain.model.LesionClass

/**
 * Regla de decisión de la tarjeta del modelo:
 * maligno si p(maligno) >= umbral de maligno; si no, no concluyente si la mayor probabilidad
 * es menor que tau; si no, la clase con mayor probabilidad.
 *
 * @param probabilities salida del modelo (después de Softmax) en el orden de [ModelCard.classOrder].
 */
fun decideScreening(probabilities: FloatArray, card: ModelCard): Classification {
    require(probabilities.size == card.classOrder.size) {
        "El modelo devolvió ${probabilities.size} valores; se esperaban ${card.classOrder.size}"
    }
    require(probabilities.all { it.isFinite() && it in 0f..1f }) {
        "Las probabilidades del modelo deben estar entre 0 y 1"
    }
    val byClass = card.classOrder.zip(probabilities.toList()).toMap()
    val scores = ClassScores(byClass)

    if (scores[LesionClass.MALIGNANT] >= card.malignantThreshold) {
        return Classification.Conclusive(LesionClass.MALIGNANT, scores)
    }
    val (topClass, topProbability) = byClass.maxBy { it.value }
    return if (topProbability < card.tau) {
        Classification.Inconclusive(scores)
    } else {
        Classification.Conclusive(topClass, scores)
    }
}
