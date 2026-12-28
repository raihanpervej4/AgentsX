package com.raihan.aiagent.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val type: String,
    val rootPath: String,
    val githubRepoUrl: String?,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val projectId: String?,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("conversationId")]
)
data class MessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val role: String,
    val content: String,
    val isError: Boolean,
    val toolCallsJson: String,
    val attachmentName: String?,
    val timestamp: Long
)

@Entity(tableName = "memory_items")
data class MemoryEntity(
    @PrimaryKey val id: String,
    val projectId: String?,
    val key: String,
    val value: String,
    val updatedAt: Long
)

@Entity(
    tableName = "build_jobs",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("projectId")]
)
data class BuildJobEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val target: String,
    val status: String,
    val progress: Int,
    val logs: String,
    val errorSummary: String?,
    val artifactUrl: String?,
    val localArtifactPath: String?,
    val createdAt: Long,
    val finishedAt: Long?
)
