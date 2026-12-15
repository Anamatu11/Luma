package co.edu.fup.innovatech.luma.data.local

import co.edu.fup.innovatech.luma.domain.model.CaseIntake
import co.edu.fup.innovatech.luma.domain.model.SkinCase

/** Cola local cifrada de casos pendientes de sincronizar. */
interface CaseQueue {
    suspend fun enqueue(case: SkinCase)
    suspend fun pending(): List<SkinCase>
    suspend fun markSynced(id: String)
}

interface CaseIntakeStore {
    suspend fun save(intake: CaseIntake, patientFullName: String)

    /** Datos del ingreso sin el nombre del paciente, o null si no existe el borrador. */
    suspend fun find(id: String): CaseIntake?
}
