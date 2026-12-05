package co.edu.fup.innovatech.luma.domain.model

import java.util.UUID

/**
 * Caso anonimizado: no incluir datos que identifiquen al paciente.
 *
 * @property id UUID creado en el teléfono; la API lo usa para evitar duplicados al sincronizar.
 * @property imagePath referencia a la foto cifrada (archivo local en el teléfono). La foto nunca
 *   se guarda dentro de la base de datos.
 * @property consentGiven siempre true: no se puede registrar un caso sin consentimiento (F1.2).
 * @property classification resultado del modelo con los puntajes de las 3 clases.
 * @property modelVersion versión del modelo que produjo el resultado.
 * @property createdAt fecha de creación en milisegundos (epoch).
 */
data class SkinCase(
    val id: String,
    val imagePath: String,
    val consentGiven: Boolean,
    val classification: Classification,
    val modelVersion: String,
    val createdAt: Long,
) {
    init {
        require(isValidId(id)) { "El id del caso debe ser un UUID en minúsculas" }
        require(imagePath.isNotBlank()) { "El caso debe tener la referencia a su foto" }
        require(consentGiven) { "No se puede registrar un caso sin consentimiento" }
        require(modelVersion.isNotBlank()) { "El caso debe indicar la versión del modelo" }
        require(createdAt > 0) { "La fecha de creación no es válida" }
    }

    companion object {
        fun newId(): String = UUID.randomUUID().toString()

        private fun isValidId(id: String): Boolean =
            runCatching { UUID.fromString(id).toString() == id }.getOrDefault(false)
    }
}
