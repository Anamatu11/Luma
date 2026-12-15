package co.edu.fup.innovatech.luma.ml

import android.content.Context
import co.edu.fup.innovatech.luma.domain.model.Classification
import java.io.Closeable

/**
 * Inferencia local del modelo principal (`assets/luma.ms`) con los umbrales de
 * `assets/model_card.json`. Cerrar con [close] al terminar.
 */
class MindSporeSkinClassifier private constructor(
    override val card: ModelCard,
    private val runner: MindSporeRunner,
) : SkinClassifier, Closeable {
    override fun classify(pixels: FloatArray): Classification =
        decideScreening(runner.run(pixels), card)

    override fun close() = runner.close()

    companion object {
        const val MODEL_ASSET = "luma.ms"
        const val CARD_ASSET = "model_card.json"

        /**
         * @throws InvalidModelCardException si la tarjeta no cumple el contrato.
         * @throws ModelNotApprovedException si la Compuerta no aprobó el modelo.
         * @throws java.io.IOException si el modelo no se puede cargar en este dispositivo.
         */
        fun load(appContext: Context): MindSporeSkinClassifier {
            val card = ModelCard.parse(readAssetText(appContext, CARD_ASSET))
            if (!card.isApproved) throw ModelNotApprovedException(card.modelVersion, card.gateStatus)
            return MindSporeSkinClassifier(card, MindSporeRunner.open(appContext, MODEL_ASSET, card.inputSize))
        }
    }
}

/**
 * Detector "piel / no piel" (`assets/skin_detector.ms`) con el umbral de
 * `assets/skin_detector_card.json`. Cerrar con [close] al terminar.
 */
class MindSporeSkinDetector private constructor(
    val card: SkinDetectorCard,
    private val runner: MindSporeRunner,
) : Closeable {
    fun check(pixels: FloatArray): SkinCheck = decideSkin(runner.run(pixels), card)

    override fun close() = runner.close()

    companion object {
        const val MODEL_ASSET = "skin_detector.ms"
        const val CARD_ASSET = "skin_detector_card.json"

        /** Mismas excepciones que [MindSporeSkinClassifier.load]. */
        fun load(appContext: Context): MindSporeSkinDetector {
            val card = SkinDetectorCard.parse(readAssetText(appContext, CARD_ASSET))
            if (!card.isApproved) throw ModelNotApprovedException(card.modelVersion, card.gateStatus)
            return MindSporeSkinDetector(card, MindSporeRunner.open(appContext, MODEL_ASSET, card.inputSize))
        }
    }
}

class ModelNotApprovedException(val modelVersion: String, val gateStatus: String) :
    IllegalStateException("El modelo $modelVersion no está aprobado por la Compuerta ($gateStatus)")
