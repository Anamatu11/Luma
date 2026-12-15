package co.edu.fup.innovatech.luma.data.local

import co.edu.fup.innovatech.luma.domain.model.CaseIntake
import co.edu.fup.innovatech.luma.domain.model.SkinCase

/** Cola local cifrada de casos pendientes de sincronizar, separada por cuenta. */
interface CaseQueue {
    suspend fun enqueue(case: SkinCase, ownerUserId: String)

    /** Casos de [ownerUserId] pendientes de envío, del más antiguo al más reciente. */
    suspend fun pendingFor(ownerUserId: String): List<SkinCase>

    suspend fun markSynced(id: String)

    /** Marca un rechazo permanente del servidor para no reintentar el caso indefinidamente. */
    suspend fun recordSyncError(id: String, error: String)
}

interface CaseIntakeStore {
    suspend fun save(intake: CaseIntake, patientFullName: String)

    /** Datos del ingreso sin el nombre del paciente, o null si no existe el borrador. */
    suspend fun find(id: String): CaseIntake?
}
