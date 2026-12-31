package com.example.data.local.raft

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.database.DatabaseDurabilityStatus
import com.example.data.local.database.DurableWalSQLiteOpenHelperFactory

/**
 * پایگاه داده اختصاصی Room برای لاگ و وضعیت پایدار Raft، کاملاً جدا از `JamBaziDatabase` فاز ۲.
 *
 * دلیل جداسازی:
 * - حفظ یکپارچگی کامل طرحواره نسخه ۱ پایگاه داده `JamBaziDatabase` فاز ۲ بدون نیاز به دستکاری آن
 * - اعمال مستقیم `JournalMode.WRITE_AHEAD_LOGGING` و `PRAGMA synchronous = FULL` از طریق
 *   [DurableWalSQLiteOpenHelperFactory] برای پایدارسازی ایمن رأی، لاگ، `durableCommitIndex` و جدول یکتایی‌سازی
 * - مهاجرت صریح و غیرمخرب (`MIGRATION_1_2`) و ممنوعیت کامل `fallbackToDestructiveMigration`
 */
@Database(
    entities = [
        RaftHardStateEntity::class,
        RaftLogEntryEntity::class,
        RaftSnapshotMetadataEntity::class,
        RaftAppliedActionEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class RaftLogDatabase : RoomDatabase() {

    abstract fun raftStorageDao(): RaftStorageDao

    fun readDurabilityStatus(): DatabaseDurabilityStatus {
        return DurableWalSQLiteOpenHelperFactory.readDurabilityStatus(openHelper.writableDatabase)
    }

    companion object {
        const val DEFAULT_DATABASE_NAME: String = "jambazi_raft_log.db"

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `raft_applied_actions` (
                        `action_id` TEXT NOT NULL,
                        `log_index` INTEGER NOT NULL,
                        PRIMARY KEY(`action_id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `raft_log_entries` ADD COLUMN `origin_peer_id` TEXT")
                db.execSQL("ALTER TABLE `raft_log_entries` ADD COLUMN `consensus_logical_ms` INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun create(
            context: Context,
            databaseName: String = DEFAULT_DATABASE_NAME,
            allowMainThreadQueries: Boolean = false
        ): RaftLogDatabase {
            val builder = Room.databaseBuilder(
                context.applicationContext,
                RaftLogDatabase::class.java,
                databaseName
            )
                .openHelperFactory(DurableWalSQLiteOpenHelperFactory(failClosedOnCorruption = true))
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)

            if (allowMainThreadQueries) {
                builder.allowMainThreadQueries()
            }
            return builder.build()
        }
    }
}
