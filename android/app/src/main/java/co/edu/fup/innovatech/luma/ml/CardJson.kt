package co.edu.fup.innovatech.luma.ml

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser

/** Lectura validada de las tarjetas JSON que acompañan a cada modelo empaquetado. */
internal object CardJson {
    private const val EXPECTED_LAYOUT = "NHWC"
    private const val EXPECTED_RANGE = "RGB 0..1"

    fun parseRoot(json: String, cardName: String): JsonObject = try {
        JsonParser.parseString(json).asJsonObject
    } catch (error: JsonParseException) {
        throw InvalidModelCardException("La tarjeta $cardName no es un JSON válido", error)
    } catch (error: IllegalStateException) {
        throw InvalidModelCardException("La tarjeta $cardName no es un objeto JSON", error)
    }

    /** Valida la entrada [1, N, N, 3] en NHWC con RGB 0..1 y devuelve N. */
    fun inputSize(root: JsonObject): Int {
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
        return shape[1]
    }

    fun check(condition: Boolean, message: () -> String) {
        if (!condition) throw InvalidModelCardException(message())
    }

    fun JsonObject.obj(name: String): JsonObject =
        get(name)?.takeIf { it.isJsonObject }?.asJsonObject ?: missing(name)

    fun JsonObject.array(name: String): JsonArray =
        get(name)?.takeIf { it.isJsonArray }?.asJsonArray ?: missing(name)

    fun JsonObject.string(name: String): String =
        get(name)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString
            ?: missing(name)

    fun JsonObject.float(name: String): Float =
        get(name)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asFloat
            ?.takeIf { it.isFinite() }
            ?: missing(name)

    private fun missing(name: String): Nothing =
        throw InvalidModelCardException("Falta el campo \"$name\" en la tarjeta del modelo")
}

class InvalidModelCardException(message: String, cause: Throwable? = null) :
    IllegalArgumentException(message, cause)
