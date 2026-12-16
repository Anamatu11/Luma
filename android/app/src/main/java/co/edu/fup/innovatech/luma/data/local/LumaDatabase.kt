package co.edu.fup.innovatech.luma.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
    entities = [CaseIntakeEntity::class, QueuedCaseEntity::class],
    version = 5,
    exportSchema = false,
)
abstract class LumaDatabase : RoomDatabase() {
    abstract fun caseDao(): CaseDao
    abstract fun caseIntakeDao(): CaseIntakeDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE case_intake_drafts ADD COLUMN healthFacilityCode TEXT")
                db.execSQL("ALTER TABLE case_intake_drafts ADD COLUMN patientFullName TEXT")
                db.execSQL("ALTER TABLE case_intake_drafts ADD COLUMN evolutionAmount INTEGER")
                db.execSQL("ALTER TABLE case_intake_drafts ADD COLUMN evolutionUnit TEXT")
                db.execSQL("ALTER TABLE case_queue ADD COLUMN healthFacilityCode TEXT")
                db.execSQL("ALTER TABLE case_queue ADD COLUMN evolutionAmount INTEGER")
                db.execSQL("ALTER TABLE case_queue ADD COLUMN evolutionUnit TEXT")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE case_intake_drafts ADD COLUMN approxAgeUnit TEXT")
                db.execSQL("ALTER TABLE case_queue ADD COLUMN approxAgeUnit TEXT")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE case_queue ADD COLUMN ownerUserId TEXT")
                db.execSQL("ALTER TABLE case_queue ADD COLUMN lastSyncError TEXT")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE case_intake_drafts ADD COLUMN consentSigner TEXT")
                db.execSQL("ALTER TABLE case_queue ADD COLUMN consentSigner TEXT")
            }
        }

        @Volatile
        private var instance: LumaDatabase? = null

        fun getInstance(context: Context): LumaDatabase =
            instance ?: synchronized(this) {
                instance ?: create(context.applicationContext).also { instance = it }
            }

        private fun create(context: Context): LumaDatabase {
            System.loadLibrary("sqlcipher")
            val passphrase = DatabasePassphraseStore(context).getOrCreate()
            val factory = SupportOpenHelperFactory(passphrase, null, true)
            return Room.databaseBuilder(
                context,
                LumaDatabase::class.java,
                DatabasePassphraseStore.DATABASE_NAME,
            )
                .openHelperFactory(factory)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build()
        }
    }
}
