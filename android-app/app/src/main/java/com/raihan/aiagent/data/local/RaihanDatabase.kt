package com.raihan.aiagent.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProjectEntity::class,
        ConversationEntity::class,
        MessageEntity::class,
        MemoryEntity::class,
        BuildJobEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class RaihanDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao
    abstract fun memoryDao(): MemoryDao
    abstract fun buildJobDao(): BuildJobDao

    companion object {
        @Volatile
        private var instance: RaihanDatabase? = null

        fun getInstance(context: Context): RaihanDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    RaihanDatabase::class.java,
                    "raihan_ai_agent.db"
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
    }
}
