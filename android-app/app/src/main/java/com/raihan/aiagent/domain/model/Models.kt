package com.raihan.aiagent.domain.model

enum class ProjectType(val displayName: String, val badge: String) {
    ANDROID("Android App (Kotlin + Compose)", "ANDROID"),
    WEBSITE("Website (HTML / CSS / JS)", "WEB"),
    REACT_WEB("React + Tailwind Web App", "REACT"),
    GAME_HTML5("2D HTML5 Canvas Game", "GAME 2D"),
    GAME_UNITY("Unity 3D Project Scaffold", "UNITY"),
    BLANK("Blank Workspace", "CUSTOM")
}

enum class AppLanguage(val code: String, val displayName: String, val speechLocale: String) {
    ENGLISH("en", "English", "en-US"),
    BENGALI("bn", "বাংলা (Bengali)", "bn-BD"),
    HINDI("hi", "हिन्दी (Hindi)", "hi-IN")
}

enum class ThemeMode(val displayName: String) {
    DARK("Cyber Dark"),
    LIGHT("Glass Light"),
    SYSTEM("System")
}

enum class BuildStatus {
    QUEUED,
    VALIDATING,
    BUILDING,
    ANALYZING_ERRORS,
    SUCCEEDED,
    FAILED,
    CANCELLED
}

enum class MessageRole {
    USER,
    ASSISTANT,
    SYSTEM,
    TOOL
}

data class GeminiModelOption(
    val id: String,
    val label: String,
    val description: String
)

val SUPPORTED_GEMINI_MODELS = listOf(
    GeminiModelOption(
        id = "gemini-2.5-flash",
        label = "Gemini 2.5 Flash",
        description = "Fast, strong coding & autonomous tool calling"
    ),
    GeminiModelOption(
        id = "gemini-2.5-pro",
        label = "Gemini 2.5 Pro",
        description = "Deep reasoning for complex architecture & debugging"
    ),
    GeminiModelOption(
        id = "gemini-2.0-flash",
        label = "Gemini 2.0 Flash",
        description = "Low-latency streaming chat & code edits"
    ),
    GeminiModelOption(
        id = "gemini-2.0-flash-lite",
        label = "Gemini 2.0 Flash Lite",
        description = "Lightweight & quota-friendly"
    )
)

data class Project(
    val id: String,
    val name: String,
    val description: String,
    val type: ProjectType,
    val rootPath: String,
    val githubRepoUrl: String? = null,
    val createdAt: Long,
    val updatedAt: Long
)

data class Conversation(
    val id: String,
    val title: String,
    val projectId: String? = null,
    val createdAt: Long,
    val updatedAt: Long
)

data class ToolExecutionRecord(
    val toolName: String,
    val summary: String,
    val argsJson: String,
    val output: String,
    val succeeded: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

data class ChatMessage(
    val id: String,
    val conversationId: String,
    val role: MessageRole,
    val content: String,
    val isStreaming: Boolean = false,
    val isError: Boolean = false,
    val toolCalls: List<ToolExecutionRecord> = emptyList(),
    val attachmentName: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

data class PendingApproval(
    val id: String,
    val toolName: String,
    val title: String,
    val description: String,
    val details: String
)

data class WorkspaceFile(
    val relativePath: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long
)

data class BuildJob(
    val id: String,
    val projectId: String,
    val target: String, // "debug-apk", "release-apk", "aab"
    val status: BuildStatus,
    val progress: Int,
    val logs: String,
    val errorSummary: String? = null,
    val artifactUrl: String? = null,
    val localArtifactPath: String? = null,
    val createdAt: Long,
    val finishedAt: Long? = null
)

data class TerminalEntry(
    val id: String,
    val command: String,
    val output: String,
    val exitCode: Int? = null,
    val isRunning: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

data class MemoryItem(
    val id: String,
    val projectId: String?, // null = global user memory
    val key: String,
    val value: String,
    val updatedAt: Long
)

data class FirebaseUserInfo(
    val uid: String,
    val email: String,
    val displayName: String? = null
)

data class GitHubStatus(
    val connected: Boolean = false,
    val username: String? = null,
    val avatarUrl: String? = null
)

data class SettingsState(
    val hasGeminiKey: Boolean = false,
    val maskedGeminiKey: String = "",
    val selectedModel: String = "gemini-2.5-flash",
    val useBackendProxyForGemini: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val ttsEnabled: Boolean = false, // Text chat remains silent by default
    val backendUrl: String = "",
    val firebaseWebApiKey: String = "",
    val githubClientId: String = "",
    val memoryEnabled: Boolean = true,
    val requireApprovalForDestructiveOps: Boolean = true,
    val firebaseUser: FirebaseUserInfo? = null,
    val githubStatus: GitHubStatus = GitHubStatus()
)
