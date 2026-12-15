package co.edu.fup.innovatech.luma.ml

import co.edu.fup.innovatech.luma.domain.model.Classification

/** Contrato de inferencia local. */
interface SkinClassifier {
    /** Tarjeta del modelo cargado: versión, umbrales y tamaño de entrada. */
    val card: ModelCard

    /** @param pixels imagen [ModelCard.inputSize] x [ModelCard.inputSize] en NHWC, RGB 0..1 */
    fun classify(pixels: FloatArray): Classification
}
