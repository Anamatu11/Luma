package co.edu.fup.innovatech.luma.data.remote

import co.edu.fup.innovatech.luma.domain.model.SkinCase

/** Comunicación HTTPS con la API en ECS (Fase 2). */
interface LumaApi {
    suspend fun uploadCase(case: SkinCase)
    /** Última versión que pasó la compuerta, o null si no hay. */
    suspend fun latestApprovedModel(): String?
}
