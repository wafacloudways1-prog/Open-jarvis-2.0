package com.openjarvis.next.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ApprovedAppDao {
    @Query("SELECT * FROM approved_apps ORDER BY isBuiltInDefault DESC, displayName ASC")
    fun observeAll(): Flow<List<ApprovedAppEntity>>

    @Query("SELECT * FROM approved_apps WHERE approved = 1")
    suspend fun getApproved(): List<ApprovedAppEntity>

    @Query("SELECT * FROM approved_apps WHERE packageName = :pkg LIMIT 1")
    suspend fun getByPackage(pkg: String): ApprovedAppEntity?

    @Query("SELECT * FROM approved_apps WHERE LOWER(displayName) LIKE '%' || LOWER(:name) || '%' LIMIT 1")
    suspend fun findByName(name: String): ApprovedAppEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(app: ApprovedAppEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(apps: List<ApprovedAppEntity>)

    @Delete
    suspend fun delete(app: ApprovedAppEntity)
}

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memories ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<MemoryEntry>>

    @Query("SELECT * FROM memories WHERE approvedByUser = 1 ORDER BY updatedAt DESC")
    suspend fun getApprovedMemories(): List<MemoryEntry>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: MemoryEntry): Long

    @Update
    suspend fun update(entry: MemoryEntry)

    @Delete
    suspend fun delete(entry: MemoryEntry)

    @Query("DELETE FROM memories")
    suspend fun clearAll()
}

@Dao
interface ActionLogDao {
    @Query("SELECT * FROM action_logs ORDER BY timestamp DESC, id DESC LIMIT :limit")
    fun observeRecent(limit: Int = 200): Flow<List<ActionLogEntity>>

    @Insert
    suspend fun insert(log: ActionLogEntity): Long

    @Query("DELETE FROM action_logs")
    suspend fun clearAll()
}

@Dao
interface CustomCommandDao {
    @Query("SELECT * FROM custom_commands ORDER BY usageCount DESC, triggerPhrase ASC")
    fun observeAll(): Flow<List<CustomCommandEntity>>

    @Query("SELECT * FROM custom_commands WHERE enabled = 1")
    suspend fun getEnabled(): List<CustomCommandEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(cmd: CustomCommandEntity): Long

    @Query("UPDATE custom_commands SET usageCount = usageCount + 1 WHERE id = :id")
    suspend fun incrementUsage(id: Long)

    @Delete
    suspend fun delete(cmd: CustomCommandEntity)
}

@Dao
interface RoutineDao {
    @Query("SELECT * FROM routines ORDER BY enabled DESC, hour ASC, minute ASC")
    fun observeAll(): Flow<List<RoutineEntity>>

    @Query("SELECT * FROM routines WHERE enabled = 1")
    suspend fun getEnabled(): List<RoutineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(routine: RoutineEntity): Long

    @Query("UPDATE routines SET lastTriggeredAt = :ts WHERE id = :id")
    suspend fun markTriggered(id: Long, ts: Long)

    @Delete
    suspend fun delete(routine: RoutineEntity)
}

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversation_history ORDER BY timestamp DESC, id DESC LIMIT :limit")
    fun observeRecent(limit: Int = 100): Flow<List<ConversationMessageEntity>>

    @Query("SELECT * FROM conversation_history ORDER BY timestamp DESC, id DESC LIMIT :limit")
    suspend fun getRecent(limit: Int = 12): List<ConversationMessageEntity>

    @Insert
    suspend fun insert(msg: ConversationMessageEntity): Long

    @Query("DELETE FROM conversation_history")
    suspend fun clearAll()
}
