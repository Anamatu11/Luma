package co.edu.fup.innovatech.luma.ml

import co.edu.fup.innovatech.luma.ml.CardJson.array
import co.edu.fup.innovatech.luma.ml.CardJson.check
import co.edu.fup.innovatech.luma.ml.CardJson.float
import co.edu.fup.innovatech.luma.ml.CardJson.obj
import co.edu.fup.innovatech.luma.ml.CardJson.string

/**
 * Datos del detector "piel / no piel" (`assets/skin_detector_card.json`). Se usa antes del
 * clasificador: si la foto no es de piel, la app pide tomar otra en lugar de clasificarla.
 *
 * @property skinThreshold probabilidad de "Piel" desde la cual la foto se acepta.
 * @property skinIndex posición de "Piel" en la salida del modelo.
 */
data class SkinDetectorCard(
    val modelVersion: String,
    val skinThreshold: Float,
    val gateStatus: String,
    val inputSize: Int,
    val skinIndex: Int,
) {
    val isApproved: Boolean
        get() = gateStatus == ModelCard.APPROVED_GATE_STATUS

    companion object {
        private const val SKIN_LABEL = "Piel"
        private const val NOT_SKIN_LABEL = "No piel"

        /** @throws InvalidModelCardException si la tarjeta no cumple el contrato que usa la app. */
        fun parse(json: String): SkinDetectorCard {
            val root = CardJson.parseRoot(json, "del detector de piel")
            val modelVersion = root.string("model").trim()
            check(modelVersion.isNotEmpty()) { "Falta la versión del detector de piel" }
            val threshold = root.float("threshold")
            check(threshold > 0f && threshold < 1f) {
                "El umbral del detector de piel debe estar entre 0 y 1"
            }
            val labels = root.array("output").map { it.asString }
            check(labels.size == 2 && labels.toSet() == setOf(SKIN_LABEL, NOT_SKIN_LABEL)) {
                "La salida del detector debe ser exactamente \"$SKIN_LABEL\" y \"$NOT_SKIN_LABEL\""
            }
            return SkinDetectorCard(
                modelVersion = modelVersion,
                skinThreshold = threshold,
                gateStatus = root.obj("gate").string("status"),
                inputSize = CardJson.inputSize(root),
                skinIndex = labels.indexOf(SKIN_LABEL),
            )
        }
    }
}

/** Resultado del detector de piel para una foto. */
data class SkinCheck(val skinProbability: Float, val isSkin: Boolean)

/** @param probabilities salida del detector (después de Softmax) en el orden de la tarjeta. */
fun decideSkin(probabilities: FloatArray, card: SkinDetectorCard): SkinCheck {
    require(probabilities.size == 2) {
        "El detector devolvió ${probabilities.size} valores; se esperaban 2"
    }
    require(probabilities.all { it.isFinite() && it in 0f..1f }) {
        "Las probabilidades del detector deben estar entre 0 y 1"
    }
    val skinProbability = probabilities[card.skinIndex]
    return SkinCheck(skinProbability, skinProbability >= card.skinThreshold)
}
