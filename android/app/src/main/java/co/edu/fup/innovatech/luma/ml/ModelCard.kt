package co.edu.fup.innovatech.luma.ml

import co.edu.fup.innovatech.luma.domain.model.LesionClass
import co.edu.fup.innovatech.luma.ml.CardJson.array
import co.edu.fup.innovatech.luma.ml.CardJson.check
import co.edu.fup.innovatech.luma.ml.CardJson.float
import co.edu.fup.innovatech.luma.ml.CardJson.obj
import co.edu.fup.innovatech.luma.ml.CardJson.string

/**
 * Datos del modelo empaquetado (`assets/model_card.json`), entregados por la canalización y la
 * Compuerta. La app no fija umbrales ni el orden de las clases en el código: los lee de aquí.
 *
 * @property modelVersion nombre y versión del modelo; se guarda en cada caso.
 * @property tau confianza mínima para un resultado concluyente.
 * @property malignantThreshold probabilidad de maligno desde la cual se alerta.
 * @property gateStatus estado de la Compuerta de equidad.
 * @property classOrder clase que corresponde a cada posición de la salida del modelo.
 */
data class ModelCard(
    val modelVersion: String,
    val tau: Float,
    val malignantThreshold: Float,
    val gateStatus: String,
    val inputSize: Int,
    val classOrder: List<LesionClass>,
) {
    /** Solo un modelo aprobado por la Compuerta puede mostrar resultados al Promotor. */
    val isApproved: Boolean
        get() = gateStatus == APPROVED_GATE_STATUS

    companion object {
        const val APPROVED_GATE_STATUS = "publishable"
        private const val MAX_MODEL_VERSION_LENGTH = 64
        private val OUTPUT_LABELS = mapOf(
            "Maligno" to LesionClass.MALIGNANT,
            "Benigno" to LesionClass.BENIGN,
            "No neoplásico" to LesionClass.NON_NEOPLASTIC,
        )

        /** @throws InvalidModelCardException si la tarjeta no cumple el contrato que usa la app. */
        fun parse(json: String): ModelCard {
            val root = CardJson.parseRoot(json, "del modelo")

            val modelVersion = root.string("model").trim()
            check(modelVersion.isNotEmpty() && modelVersion.length <= MAX_MODEL_VERSION_LENGTH) {
                "La versión del modelo debe tener entre 1 y $MAX_MODEL_VERSION_LENGTH caracteres"
            }
            val tau = root.float("tau")
            check(tau > 0f && tau <= 1f) { "El umbral tau debe estar entre 0 y 1" }
            val malignantThreshold = root.float("threshold")
            check(malignantThreshold >= 0f && malignantThreshold <= 1f) {
                "El umbral de maligno debe estar entre 0 y 1"
            }
            val gateStatus = root.obj("gate").string("status")
            val inputSize = CardJson.inputSize(root)

            val classOrder = root.array("output").map { label ->
                OUTPUT_LABELS[label.asString]
                    ?: throw InvalidModelCardException("Clase de salida desconocida: ${label.asString}")
            }
            check(classOrder.size == LesionClass.entries.size && classOrder.toSet().size == classOrder.size) {
                "La salida del modelo debe tener exactamente las 3 clases"
            }

            return ModelCard(
                modelVersion = modelVersion,
                tau = tau,
                malignantThreshold = malignantThreshold,
                gateStatus = gateStatus,
                inputSize = inputSize,
                classOrder = classOrder,
            )
        }
    }
}
