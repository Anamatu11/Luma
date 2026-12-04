package co.edu.fup.innovatech.luma.ml

import co.edu.fup.innovatech.luma.domain.model.Classification

/** Contrato de inferencia local. La implementación con MindSpore Lite va en este paquete. */
interface SkinClassifier {
    /** @param pixels imagen 224x224 ya normalizada */
    fun classify(pixels: FloatArray): Classification
}
