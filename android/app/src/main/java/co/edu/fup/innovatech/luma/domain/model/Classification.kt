package co.edu.fup.innovatech.luma.domain.model

enum class LesionClass { MALIGNANT, BENIGN, NON_NEOPLASTIC }

/**
 * Puntajes del modelo para las 3 clases (valores entre 0 y 1).
 * Siempre están las 3 clases, para que el Especialista (F2.2) pueda mostrar las barras.
 */
data class ClassScores(val values: Map<LesionClass, Float>) {
    init {
        require(values.keys == LesionClass.entries.toSet()) {
            "Se requieren los puntajes de las 3 clases: ${LesionClass.entries}"
        }
        require(values.values.all { it.isFinite() && it in 0f..1f }) {
            "Cada puntaje debe estar entre 0 y 1"
        }
    }

    operator fun get(lesion: LesionClass): Float = values.getValue(lesion)
}

/** Resultado del modelo. Concluyente o no, siempre conserva los puntajes de las 3 clases. */
sealed interface Classification {
    val scores: ClassScores

    data class Conclusive(val lesion: LesionClass, override val scores: ClassScores) : Classification

    /** El modelo no superó el umbral de confianza: se muestra como no concluyente, pero se guardan los puntajes. */
    data class Inconclusive(override val scores: ClassScores) : Classification
}
