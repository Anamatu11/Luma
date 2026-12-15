package co.edu.fup.innovatech.luma.ml

import co.edu.fup.innovatech.luma.domain.model.LesionClass
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser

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
        private const val EXPECTED_LAYOUT = "NHWC"
        private const val EXPECTED_RANGE = "RGB 0..1"
        private const val MAX_MODEL_VERSION_LENGTH = 64
        private val OUTPUT_LABELS = mapOf(
            "Maligno" to LesionClass.MALIGNANT,
            "Benigno" to LesionClass.BENIGN,
            "No neoplásico" to LesionClass.NON_NEOPLASTIC,
        )

        /** @throws InvalidModelCardException si la tarjeta no cumple el contrato que usa la app. */
        fun parse(json: String): ModelCard {
            val root = try {
                JsonParser.parseString(json).asJsonObject
            } catch (error: JsonParseException) {
                throw InvalidModelCardException("La tarjeta del modelo no es un JSON válido", error)
            } catch (error: IllegalStateException) {
                throw InvalidModelCardException("La tarjeta del modelo no es un objeto JSON", error)
            }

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

            val input = root.obj("input")
            val shape = input.array("shape").map { it.asInt }
            check(shape.size == 4 && shape[0] == 1 && shape[3] == 3 && shape[1] == shape[2]) {
                "La entrada del modelo debe tener forma [1, N, N, 3]"
            }
            check(input.string("layout") == EXPECTED_LAYOUT) {
                "La entrada del modelo debe estar en formato $EXPECTED_LAYOUT"
            }
            check(input.string("range") == EXPECTED_RANGE) {
                "La entrada del modelo debe estar en el rango $EXPECTED_RANGE"
            }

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
                inputSize = shape[1],
                classOrder = classOrder,
            )
        }

        private fun check(condition: Boolean, message: () -> String) {
            if (!condition) throw InvalidModelCardException(message())
        }

        private fun JsonObject.obj(name: String): JsonObject =
            get(name)?.takeIf { it.isJsonObject }?.asJsonObject ?: missing(name)

        private fun JsonObject.array(name: String) =
            get(name)?.takeIf { it.isJsonArray }?.asJsonArray ?: missing(name)

        private fun JsonObject.string(name: String): String =
            get(name)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString
                ?: missing(name)

        private fun JsonObject.float(name: String): Float =
            get(name)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asFloat
                ?.takeIf { it.isFinite() }
                ?: missing(name)

        private fun missing(name: String): Nothing =
            throw InvalidModelCardException("Falta el campo \"$name\" en la tarjeta del modelo")
    }
}

class InvalidModelCardException(message: String, cause: Throwable? = null) :
    IllegalArgumentException(message, cause)
