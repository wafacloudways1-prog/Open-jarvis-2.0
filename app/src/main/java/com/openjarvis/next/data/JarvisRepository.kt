package com.openjarvis.next.data

import kotlinx.coroutines.flow.Flow

class JarvisRepository(private val db: JarvisDatabase) {
    val approvedApps: Flow<List<ApprovedAppEntity>> = db.approvedAppDao().observeAll()
    val memories: Flow<List<MemoryEntry>> = db.memoryDao().observeAll()
    val actionLogs: Flow<List<ActionLogEntity>> = db.actionLogDao().observeRecent(250)
    val customCommands: Flow<List<CustomCommandEntity>> = db.customCommandDao().observeAll()
    val routines: Flow<List<RoutineEntity>> = db.routineDao().observeAll()
    val conversations: Flow<List<ConversationMessageEntity>> = db.conversationDao().observeRecent(100)

    suspend fun ensureDefaultAppsSeeded() {
        db.approvedAppDao().insertAllIgnore(JarvisDatabase.INITIAL_APPS)
    }

    suspend fun getApprovedApps(): List<ApprovedAppEntity> = db.approvedAppDao().getApproved()

    suspend fun getAppByPackage(pkg: String): ApprovedAppEntity? = db.approvedAppDao().getByPackage(pkg)

    suspend fun findAppByName(name: String): ApprovedAppEntity? = db.approvedAppDao().findByName(name)

    suspend fun upsertApp(app: ApprovedAppEntity) = db.approvedAppDao().upsert(app)

    suspend fun deleteApp(app: ApprovedAppEntity) = db.approvedAppDao().delete(app)

    suspend fun isPackageApproved(pkg: String): Boolean =
        db.approvedAppDao().getByPackage(pkg)?.approved == true

    suspend fun logEvent(
        stage: String,
        message: String,
        commandText: String = "",
        intentName: String = "",
        targetApp: String = "",
        status: String = "INFO"
    ) {
        db.actionLogDao().insert(
            ActionLogEntity(
                timestamp = System.currentTimeMillis(),
                stage = stage,
                message = message,
                commandText = commandText,
                intentName = intentName,
                targetApp = targetApp,
                status = status
            )
        )
    }

    suspend fun clearLogs() = db.actionLogDao().clearAll()

    suspend fun saveMemory(entry: MemoryEntry): Long = db.memoryDao().upsert(entry)
    suspend fun updateMemory(entry: MemoryEntry) = db.memoryDao().update(entry.copy(updatedAt = System.currentTimeMillis()))
    suspend fun deleteMemory(entry: MemoryEntry) = db.memoryDao().delete(entry)
    suspend fun clearMemories() = db.memoryDao().clearAll()
    suspend fun getApprovedMemories(): List<MemoryEntry> = db.memoryDao().getApprovedMemories()

    suspend fun addConversation(role: String, text: String, language: String = "en") {
        db.conversationDao().insert(
            ConversationMessageEntity(role = role, text = text, language = language)
        )
    }
    suspend fun getRecentConversation(limit: Int = 10): List<ConversationMessageEntity> =
        db.conversationDao().getRecent(limit).reversed()
    suspend fun clearConversations() = db.conversationDao().clearAll()

    suspend fun saveCustomCommand(cmd: CustomCommandEntity): Long = db.customCommandDao().upsert(cmd)
    suspend fun deleteCustomCommand(cmd: CustomCommandEntity) = db.customCommandDao().delete(cmd)
    suspend fun getEnabledCustomCommands(): List<CustomCommandEntity> = db.customCommandDao().getEnabled()
    suspend fun incrementCommandUsage(id: Long) = db.customCommandDao().incrementUsage(id)

    suspend fun saveRoutine(routine: RoutineEntity): Long = db.routineDao().upsert(routine)
    suspend fun deleteRoutine(routine: RoutineEntity) = db.routineDao().delete(routine)
    suspend fun getEnabledRoutines(): List<RoutineEntity> = db.routineDao().getEnabled()
    suspend fun markRoutineTriggered(id: Long) = db.routineDao().markTriggered(id, System.currentTimeMillis())
}
