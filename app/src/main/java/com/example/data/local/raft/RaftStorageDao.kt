package com.example.data.local.raft

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

/**
 * DAO همگام و تراکنشی برای ذخیره‌سازی پایدار لاگ و وضعیت سخت Raft در SQLite (WAL + synchronous=FULL).
 */
@Dao
interface RaftStorageDao {

    @Query("SELECT * FROM raft_hard_state WHERE singleton_id = :id LIMIT 1")
    fun loadHardState(id: Int = RaftHardStateEntity.SINGLETON_ID): RaftHardStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun saveHardState(entity: RaftHardStateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertEntries(entries: List<RaftLogEntryEntity>)

    @Query("DELETE FROM raft_log_entries WHERE log_index >= :fromIndexInclusive")
    fun deleteFromIndex(fromIndexInclusive: Long)

    @Transaction
    fun replaceSuffix(fromIndexInclusive: Long, entries: List<RaftLogEntryEntity>) {
        deleteFromIndex(fromIndexInclusive)
        if (entries.isNotEmpty()) {
            insertEntries(entries)
        }
    }

    @Query("SELECT * FROM raft_log_entries WHERE log_index = :index LIMIT 1")
    fun loadEntry(index: Long): RaftLogEntryEntity?

    @Query(
        "SELECT * FROM raft_log_entries " +
            "WHERE log_index >= :fromIndexInclusive AND log_index <= :toIndexInclusive " +
            "ORDER BY log_index ASC"
    )
    fun loadLogRange(fromIndexInclusive: Long, toIndexInclusive: Long): List<RaftLogEntryEntity>

    @Query("SELECT * FROM raft_log_entries ORDER BY log_index DESC LIMIT 1")
    fun loadLastEntry(): RaftLogEntryEntity?

    @Query("SELECT * FROM raft_snapshot_metadata WHERE singleton_id = :id LIMIT 1")
    fun loadSnapshotMetadata(id: Int = RaftSnapshotMetadataEntity.SINGLETON_ID): RaftSnapshotMetadataEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun saveSnapshotMetadata(entity: RaftSnapshotMetadataEntity)

    @Query("SELECT log_index FROM raft_log_entries WHERE action_id = :actionId ORDER BY log_index ASC LIMIT 1")
    fun findFirstIndexByActionId(actionId: String): Long?

    @Query("SELECT log_index FROM raft_log_entries WHERE term = :term AND log_index >= :fromIndexInclusive ORDER BY log_index ASC LIMIT 1")
    fun findFirstIndexOfTerm(term: Long, fromIndexInclusive: Long): Long?

    @Query("SELECT log_index FROM raft_log_entries WHERE term = :term AND log_index >= :fromIndexInclusive ORDER BY log_index DESC LIMIT 1")
    fun findLastIndexOfTerm(term: Long, fromIndexInclusive: Long): Long?

    @Query("SELECT * FROM raft_log_entries WHERE entry_type = :entryType AND log_index >= :fromIndexInclusive ORDER BY log_index ASC")
    fun loadEntriesByType(entryType: String, fromIndexInclusive: Long): List<RaftLogEntryEntity>

    @Query("SELECT action_id FROM raft_applied_actions")
    fun loadAppliedActionIds(): List<String>

    @Query("SELECT 1 FROM raft_applied_actions WHERE action_id = :actionId LIMIT 1")
    fun isActionAppliedMarker(actionId: String): Int?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun insertAppliedAction(entity: RaftAppliedActionEntity)
}
