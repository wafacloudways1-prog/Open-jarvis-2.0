package com.openjarvis.next.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "approved_apps")
data class ApprovedAppEntity(
    @PrimaryKey val packageName: String,
    val displayName: String,
    val approved: Boolean = false,
    val allowLaunch: Boolean = true,
    val allowReadScreen: Boolean = false,
    val allowUiAutomation: Boolean = false,
    val allowNotifications: Boolean = false,
    val isBuiltInDefault: Boolean = false,
    val approvedSectionHint: String = ""
)

@Entity(tableName = "memories")
data class MemoryEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String, // PREFERENCE, FACT, SHORTCUT, CONTEXT
    val key: String,
    val content: String,
    val approvedByUser: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "action_logs")
data class ActionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val stage: String, // VOICE, AI, PERMISSION, CONFIRMATION, EXECUTION, RESULT, CANCELLED, ERROR, SYSTEM
    val message: String,
    val commandText: String = "",
    val intentName: String = "",
    val targetApp: String = "",
    val status: String = "INFO" // INFO, OK, PENDING, DENIED, CANCELLED, ERROR
)

@Entity(tableName = "custom_commands")
data class CustomCommandEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val triggerPhrase: String,
    val description: String,
    val actionType: String, // OPEN_APP, SEARCH_WEB, SEARCH_YOUTUBE, SET_ALARM, SPEAK, TOGGLE_FLASHLIGHT, OPEN_SETTING
    val actionPayload: String,
    val requireConfirmation: Boolean = false,
    val usageCount: Int = 0,
    val enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val triggerType: String, // TIME, LOCATION
    val hour: Int = 7,
    val minute: Int = 0,
    val daysMask: Int = 0b1111111, // Sun..Sat bits
    val latitude: Double? = null,
    val longitude: Double? = null,
    val radiusMeters: Float = 200f,
    val commandPrompt: String,
    val requireConfirmation: Boolean = true,
    val enabled: Boolean = true,
    val lastTriggeredAt: Long = 0L
)

@Entity(tableName = "conversation_history")
data class ConversationMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String, // user, assistant, system
    val text: String,
    val language: String = "en",
    val timestamp: Long = System.currentTimeMillis()
)
