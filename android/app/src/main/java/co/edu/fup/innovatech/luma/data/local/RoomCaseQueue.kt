package co.edu.fup.innovatech.luma.data.local

import android.content.Context
import co.edu.fup.innovatech.luma.domain.model.CaseIntake
import co.edu.fup.innovatech.luma.domain.model.SkinCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class RoomCaseQueue(context: Context) : CaseQueue, CaseIntakeStore {
    private val appContext = context.applicationContext

    override suspend fun enqueue(case: SkinCase) {
        withContext(Dispatchers.IO) {
            LumaDatabase.getInstance(appContext).caseDao().enqueue(QueuedCaseEntity.fromDomain(case))
        }
    }

    override suspend fun pending(): List<SkinCase> = withContext(Dispatchers.IO) {
        LumaDatabase.getInstance(appContext).caseDao().pending().map(QueuedCaseEntity::toDomain)
    }

    override suspend fun markSynced(id: String) {
        withContext(Dispatchers.IO) {
            val updated = LumaDatabase.getInstance(appContext)
                .caseDao()
                .markSynced(id, System.currentTimeMillis())
            check(updated == 1) { "No existe un caso pendiente con id $id" }
        }
    }

    override suspend fun save(intake: CaseIntake, patientFullName: String) {
        withContext(Dispatchers.IO) {
            LumaDatabase.getInstance(appContext)
                .caseIntakeDao()
                .save(CaseIntakeEntity.fromDomain(intake, patientFullName))
        }
    }

    override suspend fun find(id: String): CaseIntake? = withContext(Dispatchers.IO) {
        LumaDatabase.getInstance(appContext).caseIntakeDao().find(id)?.toDomain()
    }
}
