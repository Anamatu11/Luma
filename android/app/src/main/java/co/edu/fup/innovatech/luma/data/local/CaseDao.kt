package co.edu.fup.innovatech.luma.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CaseDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun enqueue(queuedCase: QueuedCaseEntity)

    /** Pendientes de una cuenta que el servidor no rechazó de forma permanente. */
    @Query(
        "SELECT * FROM case_queue WHERE syncedAt IS NULL AND lastSyncError IS NULL " +
            "AND ownerUserId = :ownerUserId ORDER BY createdAt",
    )
    suspend fun pendingFor(ownerUserId: String): List<QueuedCaseEntity>

    @Query("SELECT COUNT(*) FROM case_queue WHERE syncedAt IS NULL AND ownerUserId = :ownerUserId")
    fun observePendingCount(ownerUserId: String): Flow<Int>

    @Query(
        "SELECT COUNT(*) FROM case_queue WHERE ownerUserId = :ownerUserId " +
            "AND createdAt >= :sinceMillis",
    )
    fun observeCreatedSince(ownerUserId: String, sinceMillis: Long): Flow<Int>

    @Query("UPDATE case_queue SET syncedAt = COALESCE(syncedAt, :syncedAt) WHERE id = :id")
    suspend fun markSynced(id: String, syncedAt: Long): Int

    @Query("UPDATE case_queue SET lastSyncError = :error WHERE id = :id AND syncedAt IS NULL")
    suspend fun recordSyncError(id: String, error: String): Int
}

@Dao
interface CaseIntakeDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(intake: CaseIntakeEntity)

    @Query("SELECT * FROM case_intake_drafts WHERE id = :id")
    suspend fun find(id: String): CaseIntakeEntity?

    @Query("DELETE FROM case_intake_drafts WHERE id = :id")
    suspend fun delete(id: String): Int

    /** Nombres guardados solo en este teléfono para los casos indicados. */
    @Query(
        "SELECT id, patientFullName FROM case_intake_drafts " +
            "WHERE id IN (:ids) AND patientFullName IS NOT NULL",
    )
    suspend fun patientNames(ids: List<String>): List<PatientNameRow>
}

data class PatientNameRow(
    val id: String,
    val patientFullName: String,
)
