package com.raihan.aiagent.data.repository

import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.reflect.TypeToken
import com.raihan.aiagent.core.PreferencesStore
import com.raihan.aiagent.core.SecureStore
import com.raihan.aiagent.data.local.*
import com.raihan.aiagent.data.remote.BackendClient
import com.raihan.aiagent.data.remote.FirebaseAuthHelper
import com.raihan.aiagent.data.remote.GeminiClient
import com.raihan.aiagent.data.workspace.ProjectWorkspaceManager
import com.raihan.aiagent.domain.agent.AgentEngine
import com.raihan.aiagent.domain.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File
import java.util.UUID

class RaihanRepository(
    private val db: RaihanDatabase,
    val secureStore: SecureStore,
    val prefs: PreferencesStore,
    val workspaceManager: ProjectWorkspaceManager,
    val geminiClient: GeminiClient,
    val backendClient: BackendClient,
    val firebaseAuth: FirebaseAuthHelper,
    val agentEngine: AgentEngine
) {
    private val gson = Gson()
    private val toolListType = object : TypeToken<List<ToolExecutionRecord>>() {}.type

    fun observeProjects(): Flow<List<Project>> =
        db.projectDao().observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun getProject(id: String): Project? = db.projectDao().getById(id)?.toDomain()

    suspend fun createProject(name: String, description: String, type: ProjectType): Project {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val rootDir = workspaceManager.createProjectWorkspace(id, name, type)
        val project = Project(
            id = id,
            name = name.trim().ifBlank { "Untitled Project" },
            description = description.trim(),
            type = type,
            rootPath = rootDir.absolutePath,
            createdAt = now,
            updatedAt = now
        )
        db.projectDao().upsert(project.toEntity())
        return project
    }

    suspend fun renameProject(project: Project, newName: String) {
        db.projectDao().upsert(project.copy(name = newName.trim(), updatedAt = System.currentTimeMillis()).toEntity())
    }

    suspend fun deleteProject(project: Project) {
        workspaceManager.deleteProjectWorkspace(project.id)
        db.projectDao().deleteById(project.id)
    }

    fun observeConversations(): Flow<List<Conversation>> =
        db.conversationDao().observeAll().map { list -> list.map { it.toDomain() } }

    fun searchConversations(query: String): Flow<List<Conversation>> =
        if (query.isBlank()) observeConversations()
        else db.conversationDao().search(query.trim()).map { list -> list.map { it.toDomain() } }

    suspend fun createConversation(title: String, projectId: String? = null): Conversation {
        val now = System.currentTimeMillis()
        val conv = Conversation(
            id = UUID.randomUUID().toString(),
            title = title.trim().ifBlank { "New Chat" },
            projectId = projectId,
            createdAt = now,
            updatedAt = now
        )
        db.conversationDao().upsert(conv.toEntity())
        return conv
    }

    suspend fun renameConversation(id: String, title: String) {
        db.conversationDao().rename(id, title.trim(), System.currentTimeMillis())
    }

    suspend fun deleteConversation(id: String) {
        db.conversationDao().deleteById(id)
    }

    fun observeMessages(conversationId: String): Flow<List<ChatMessage>> =
        db.messageDao().observeForConversation(conversationId).map { list -> list.map { it.toDomain() } }

    suspend fun saveMessage(message: ChatMessage) {
        db.messageDao().upsert(message.toEntity())
        db.conversationDao().touch(message.conversationId, System.currentTimeMillis())
    }

    suspend fun buildGeminiHistory(conversationId: String): JsonArray {
        val history = db.messageDao().getForConversation(conversationId).takeLast(24)
        return JsonArray().apply {
            for (msg in history) {
                if (msg.isError) continue
                val role = if (msg.role == MessageRole.USER.name) "user" else "model"
                val content = buildString {
                    if (!msg.attachmentName.isNullOrBlank()) appendLine("[Attached file: ${msg.attachmentName}]")
                    append(msg.content)
                }
                add(JsonObject().apply {
                    addProperty("role", role)
                    add("parts", JsonArray().apply {
                        add(JsonObject().apply { addProperty("text", content) })
                    })
                })
            }
        }
    }

    fun observeMemory(): Flow<List<MemoryItem>> =
        db.memoryDao().observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun getRelevantMemory(projectId: String?): List<MemoryItem> =
        db.memoryDao().getRelevant(projectId).map { it.toDomain() }

    suspend fun addMemory(projectId: String?, key: String, value: String) {
        val item = MemoryEntity(
            id = UUID.randomUUID().toString(),
            projectId = projectId,
            key = key.trim(),
            value = value.trim(),
            updatedAt = System.currentTimeMillis()
        )
        db.memoryDao().upsert(item)
    }

    suspend fun deleteMemory(id: String) {
        db.memoryDao().deleteById(id)
    }

    suspend fun clearAllMemory() {
        db.memoryDao().clearAll()
    }

    fun observeBuilds(projectId: String): Flow<List<BuildJob>> =
        db.buildJobDao().observeForProject(projectId).map { list -> list.map { it.toDomain() } }

    suspend fun saveBuildJob(job: BuildJob) {
        db.buildJobDao().upsert(job.toEntity())
    }

    fun exportProjectZip(project: Project): File =
        workspaceManager.exportProjectZip(project.rootPath, project.name)

    fun readSettings(): SettingsState = SettingsState(
        hasGeminiKey = secureStore.geminiApiKey.isNotBlank(),
        maskedGeminiKey = secureStore.maskedGeminiApiKey(),
        selectedModel = prefs.selectedModel,
        useBackendProxyForGemini = prefs.useBackendProxyForGemini,
        themeMode = prefs.themeMode,
        language = prefs.language,
        ttsEnabled = prefs.ttsEnabled,
        backendUrl = prefs.backendUrl,
        firebaseWebApiKey = secureStore.firebaseWebApiKey,
        githubClientId = prefs.githubClientId,
        memoryEnabled = prefs.memoryEnabled,
        requireApprovalForDestructiveOps = prefs.requireApprovalForDestructiveOps,
        firebaseUser = firebaseAuth.currentUser(),
        githubStatus = GitHubStatus(
            connected = secureStore.githubAccessToken.isNotBlank(),
            username = secureStore.githubUsername.ifBlank { null }
        )
    )

    private fun ProjectEntity.toDomain() = Project(
        id = id, name = name, description = description,
        type = runCatching { ProjectType.valueOf(type) }.getOrDefault(ProjectType.BLANK),
        rootPath = rootPath, githubRepoUrl = githubRepoUrl,
        createdAt = createdAt, updatedAt = updatedAt
    )

    private fun Project.toEntity() = ProjectEntity(
        id = id, name = name, description = description, type = type.name,
        rootPath = rootPath, githubRepoUrl = githubRepoUrl,
        createdAt = createdAt, updatedAt = updatedAt
    )

    private fun ConversationEntity.toDomain() = Conversation(id, title, projectId, createdAt, updatedAt)
    private fun Conversation.toEntity() = ConversationEntity(id, title, projectId, createdAt, updatedAt)

    private fun MessageEntity.toDomain() = ChatMessage(
        id = id,
        conversationId = conversationId,
        role = runCatching { MessageRole.valueOf(role) }.getOrDefault(MessageRole.ASSISTANT),
        content = content,
        isError = isError,
        toolCalls = runCatching {
            gson.fromJson<List<ToolExecutionRecord>>(toolCallsJson, toolListType)
        }.getOrDefault(emptyList()),
        attachmentName = attachmentName,
        timestamp = timestamp
    )

    private fun ChatMessage.toEntity() = MessageEntity(
        id = id,
        conversationId = conversationId,
        role = role.name,
        content = content,
        isError = isError,
        toolCallsJson = gson.toJson(toolCalls),
        attachmentName = attachmentName,
        timestamp = timestamp
    )

    private fun MemoryEntity.toDomain() = MemoryItem(id, projectId, key, value, updatedAt)

    private fun BuildJobEntity.toDomain() = BuildJob(
        id = id, projectId = projectId, target = target,
        status = runCatching { BuildStatus.valueOf(status) }.getOrDefault(BuildStatus.FAILED),
        progress = progress, logs = logs, errorSummary = errorSummary,
        artifactUrl = artifactUrl, localArtifactPath = localArtifactPath,
        createdAt = createdAt, finishedAt = finishedAt
    )

    private fun BuildJob.toEntity() = BuildJobEntity(
        id = id, projectId = projectId, target = target, status = status.name,
        progress = progress, logs = logs, errorSummary = errorSummary,
        artifactUrl = artifactUrl, localArtifactPath = localArtifactPath,
        createdAt = createdAt, finishedAt = finishedAt
    )
}
