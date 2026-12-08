package co.edu.fup.innovatech.luma.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface CaseDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun enqueue(queuedCase: QueuedCaseEntity)

    @Query("SELECT * FROM case_queue WHERE syncedAt IS NULL ORDER BY createdAt")
    suspend fun pending(): List<QueuedCaseEntity>

    @Query("UPDATE case_queue SET syncedAt = COALESCE(syncedAt, :syncedAt) WHERE id = :id")
    suspend fun markSynced(id: String, syncedAt: Long): Int
}

@Dao
interface CaseIntakeDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(intake: CaseIntakeEntity)

    @Query("SELECT * FROM case_intake_drafts WHERE id = :id")
    suspend fun find(id: String): CaseIntakeEntity?

    @Query("DELETE FROM case_intake_drafts WHERE id = :id")
    suspend fun delete(id: String): Int
}
