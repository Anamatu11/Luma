package co.edu.fup.innovatech.luma.domain.model

enum class LesionClass { MALIGNANT, BENIGN, NON_NEOPLASTIC }

sealed interface Classification {
    data class Conclusive(val lesion: LesionClass, val scores: Map<LesionClass, Float>) : Classification
    data object Inconclusive : Classification
}
