package co.edu.fup.innovatech.luma.domain.model

/** Caso anonimizado: no incluir datos que identifiquen al paciente. */
data class SkinCase(
    val id: String,
    val imagePath: String,
    val consentGiven: Boolean,
    val modelVersion: String,
    val createdAt: Long,
)
