package co.edu.fup.innovatech.luma.data.local

import android.content.Context
import co.edu.fup.innovatech.luma.domain.model.CaseIntake
import co.edu.fup.innovatech.luma.domain.model.SkinCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

class RoomCaseQueue(context: Context) : CaseQueue, CaseIntakeStore {
    private val appContext = context.applicationContext
    private val database: LumaDatabase
        get() = LumaDatabase.getInstance(appContext)

    override suspend fun enqueue(case: SkinCase, ownerUserId: String) {
        require(ownerUserId.isNotBlank()) { "El caso debe tener una cuenta propietaria" }
        withContext(Dispatchers.IO) {
            database.caseDao().enqueue(QueuedCaseEntity.fromDomain(case, ownerUserId))
        }
    }

    override suspend fun pendingFor(ownerUserId: String): List<SkinCase> = withContext(Dispatchers.IO) {
        database.caseDao().pendingFor(ownerUserId).map(QueuedCaseEntity::toDomain)
    }

    override suspend fun markSynced(id: String) {
        withContext(Dispatchers.IO) {
            val updated = database.caseDao().markSynced(id, System.currentTimeMillis())
            check(updated == 1) { "No existe un caso pendiente con id $id" }
        }
    }

    override suspend fun recordSyncError(id: String, error: String) {
        withContext(Dispatchers.IO) { database.caseDao().recordSyncError(id, error.take(500)) }
    }

    // La base se abre fuera del hilo principal (la llave se descifra con AndroidKeyStore).
    fun observePendingCount(ownerUserId: String): Flow<Int> =
        flow { emitAll(database.caseDao().observePendingCount(ownerUserId)) }.flowOn(Dispatchers.IO)

    fun observeCreatedSince(ownerUserId: String, sinceMillis: Long): Flow<Int> =
        flow { emitAll(database.caseDao().observeCreatedSince(ownerUserId, sinceMillis)) }
            .flowOn(Dispatchers.IO)

    override suspend fun save(intake: CaseIntake, patientFullName: String) {
        withContext(Dispatchers.IO) {
            database.caseIntakeDao().save(CaseIntakeEntity.fromDomain(intake, patientFullName))
        }
    }

    override suspend fun find(id: String): CaseIntake? = withContext(Dispatchers.IO) {
        database.caseIntakeDao().find(id)?.toDomain()
    }
}
