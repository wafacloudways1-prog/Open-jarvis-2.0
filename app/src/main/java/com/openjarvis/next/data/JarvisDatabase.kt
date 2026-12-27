package com.openjarvis.next.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        ApprovedAppEntity::class,
        MemoryEntry::class,
        ActionLogEntity::class,
        CustomCommandEntity::class,
        RoutineEntity::class,
        ConversationMessageEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class JarvisDatabase : RoomDatabase() {
    abstract fun approvedAppDao(): ApprovedAppDao
    abstract fun memoryDao(): MemoryDao
    abstract fun actionLogDao(): ActionLogDao
    abstract fun customCommandDao(): CustomCommandDao
    abstract fun routineDao(): RoutineDao
    abstract fun conversationDao(): ConversationDao

    companion object {
        @Volatile
        private var INSTANCE: JarvisDatabase? = null

        val INITIAL_APPS = listOf(
            ApprovedAppEntity(
                packageName = "com.whatsapp",
                displayName = "WhatsApp",
                approved = false,
                isBuiltInDefault = true,
                approvedSectionHint = "Chats"
            ),
            ApprovedAppEntity(
                packageName = "com.google.android.youtube",
                displayName = "YouTube",
                approved = false,
                isBuiltInDefault = true,
                approvedSectionHint = "Home / Search"
            ),
            ApprovedAppEntity(
                packageName = "com.android.chrome",
                displayName = "Chrome",
                approved = false,
                isBuiltInDefault = true,
                approvedSectionHint = "Browser / Search"
            ),
            ApprovedAppEntity(
                packageName = "com.google.android.dialer",
                displayName = "Phone",
                approved = false,
                isBuiltInDefault = true,
                approvedSectionHint = "Dialer"
            ),
            ApprovedAppEntity(
                packageName = "com.google.android.apps.messaging",
                displayName = "Messages",
                approved = false,
                isBuiltInDefault = true,
                approvedSectionHint = "SMS Inbox"
            ),
            ApprovedAppEntity(
                packageName = "com.instagram.android",
                displayName = "Instagram",
                approved = false,
                isBuiltInDefault = true,
                approvedSectionHint = "Home"
            ),
            ApprovedAppEntity(
                packageName = "com.android.settings",
                displayName = "Settings",
                approved = false,
                isBuiltInDefault = true,
                approvedSectionHint = "System Settings"
            ),
            ApprovedAppEntity(
                packageName = "com.android.camera2",
                displayName = "Camera",
                approved = false,
                isBuiltInDefault = true,
                approvedSectionHint = "Photo Mode"
            )
        )

        fun getInstance(context: Context): JarvisDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    JarvisDatabase::class.java,
                    "open_jarvis_next.db"
                )
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                getInstance(context).approvedAppDao().insertAllIgnore(INITIAL_APPS)
                            }
                        }
                    })
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
