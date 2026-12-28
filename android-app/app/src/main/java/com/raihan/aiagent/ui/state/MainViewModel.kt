package com.raihan.aiagent.ui.state

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.raihan.aiagent.core.AppContainer
import com.raihan.aiagent.domain.model.*
import com.raihan.aiagent.ui.navigation.AppScreen
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

data class EditorTab(
    val relativePath: String,
    val content: String,
    val originalContent: String
) {
    val isDirty: Boolean get() = content != originalContent
    val fileName: String get() = relativePath.substringAfterLast('/')
}

class MainViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.repository
    private val workspace = container.workspaceManager
    private val voice = container.voiceManager

    private val _currentScreen = MutableStateFlow(AppScreen.Chat)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _settings = MutableStateFlow(repo.readSettings())
    val settings: StateFlow<SettingsState> = _settings.asStateFlow()

    private val _agentMode = MutableStateFlow(repo.prefs.agentModeEnabled)
    val agentMode: StateFlow<Boolean> = _agentMode.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _agentStatusText = MutableStateFlow("")
    val agentStatusText: StateFlow<String> = _agentStatusText.asStateFlow()

    private val _pendingApproval = MutableStateFlow<PendingApproval?>(null)
    val pendingApproval: StateFlow<PendingApproval?> = _pendingApproval.asStateFlow()
    private var approvalDeferred: CompletableDeferred<Boolean>? = null

    val isListening: StateFlow<Boolean> = voice.isListening
    val isSpeaking: StateFlow<Boolean> = voice.isSpeaking

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val projects: StateFlow<List<Project>> = repo.observeProjects()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _activeProjectId = MutableStateFlow<String?>(null)
    val activeProject: StateFlow<Project?> = combine(projects, _activeProjectId) { list, id ->
        list.firstOrNull { it.id == id } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.Lazily, null)

    val conversations: StateFlow<List<Conversation>> = _searchQuery
        .flatMapLatest { q -> repo.searchConversations(q) }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    val messages: StateFlow<List<ChatMessage>> = _activeConversationId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repo.observeMessages(id)
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _streamingMessage = MutableStateFlow<ChatMessage?>(null)
    val streamingMessage: StateFlow<ChatMessage?> = _streamingMessage.asStateFlow()

    val memoryItems: StateFlow<List<MemoryItem>> = repo.observeMemory()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val buildJobs: StateFlow<List<BuildJob>> = activeProject
        .flatMapLatest { proj ->
            if (proj == null) flowOf(emptyList()) else repo.observeBuilds(proj.id)
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    // Editor state
    private val _workspaceFiles = MutableStateFlow<List<WorkspaceFile>>(emptyList())
    val workspaceFiles: StateFlow<List<WorkspaceFile>> = _workspaceFiles.asStateFlow()

    private val _editorTabs = MutableStateFlow<List<EditorTab>>(emptyList())
    val editorTabs: StateFlow<List<EditorTab>> = _editorTabs.asStateFlow()

    private val _activeTabPath = MutableStateFlow<String?>(null)
    val activeTabPath: StateFlow<String?> = _activeTabPath.asStateFlow()

    // Terminal state
    private val _terminalEntries = MutableStateFlow<List<TerminalEntry>>(emptyList())
    val terminalEntries: StateFlow<List<TerminalEntry>> = _terminalEntries.asStateFlow()
    private val _runningTerminalTaskId = MutableStateFlow<String?>(null)
    val runningTerminalTaskId: StateFlow<String?> = _runningTerminalTaskId.asStateFlow()

    // Attachment state for chat composer
    private val _attachedFileName = MutableStateFlow<String?>(null)
    val attachedFileName: StateFlow<String?> = _attachedFileName.asStateFlow()
    private var attachedFileContent: String? = null

    private var activeChatJob: Job? = null
    private var activeBuildPollJob: Job? = null

    init {
        viewModelScope.launch {
            val existing = repo.observeConversations().first()
            if (existing.isNotEmpty()) {
                _activeConversationId.value = existing.first().id
            } else {
                val created = repo.createConversation("Welcome to RAIHAN AI")
                _activeConversationId.value = created.id
            }
        }
        viewModelScope.launch {
            activeProject.collectLatest { project ->
                if (project != null) refreshWorkspaceFiles(project)
                else _workspaceFiles.value = emptyList()
            }
        }
    }

    fun navigate(screen: AppScreen) {
        _currentScreen.value = screen
        if (screen == AppScreen.CodeEditor || screen == AppScreen.Workspace || screen == AppScreen.Preview) {
            activeProject.value?.let { refreshWorkspaceFiles(it) }
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun showBanner(msg: String) {
        _statusBanner.value = msg
    }

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun toggleAgentMode(enabled: Boolean) {
        repo.prefs.agentModeEnabled = enabled
        _agentMode.value = enabled
    }

    // ---- Conversations ----
    fun newChat() {
        viewModelScope.launch {
            val conv = repo.createConversation("New Chat", activeProject.value?.id)
            _activeConversationId.value = conv.id
            _currentScreen.value = AppScreen.Chat
        }
    }

    fun selectConversation(conv: Conversation) {
        _activeConversationId.value = conv.id
        if (conv.projectId != null) _activeProjectId.value = conv.projectId
        _currentScreen.value = AppScreen.Chat
    }

    fun renameConversation(conv: Conversation, newTitle: String) {
        viewModelScope.launch { repo.renameConversation(conv.id, newTitle) }
    }

    fun deleteConversation(conv: Conversation) {
        viewModelScope.launch {
            repo.deleteConversation(conv.id)
            if (_activeConversationId.value == conv.id) {
                val next = repo.observeConversations().first().firstOrNull()
                _activeConversationId.value = next?.id ?: repo.createConversation("New Chat").id
            }
        }
    }

    // ---- Attachments ----
    fun attachUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                var displayName = "attachment"
                context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (c.moveToFirst() && idx >= 0) displayName = c.getString(idx)
                }
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                    it.readText().take(24000)
                }.orEmpty()
                _attachedFileName.value = displayName
                attachedFileContent = text
                showBanner("Attached: $displayName")
            }.onFailure {
                showBanner("Could not read attachment: ${it.message}")
            }
        }
    }

    fun clearAttachment() {
        _attachedFileName.value = null
        attachedFileContent = null
    }

    // ---- Chat & Autonomous Agent ----
    fun sendMessage(userText: String) {
        val trimmed = userText.trim()
        if (trimmed.isEmpty() || _isBusy.value) return

        val hasProxy = repo.prefs.useBackendProxyForGemini && repo.prefs.backendUrl.isNotBlank()
        if (!hasProxy && repo.secureStore.geminiApiKey.isBlank()) {
            showBanner("Add your Gemini API Key in Settings first.")
            _currentScreen.value = AppScreen.Settings
            return
        }

        activeChatJob = viewModelScope.launch {
            val convId = _activeConversationId.value ?: repo.createConversation(trimmed.take(36)).id.also {
                _activeConversationId.value = it
            }
            val currentConv = conversations.value.firstOrNull { it.id == convId }
            if (currentConv != null && (currentConv.title == "New Chat" || currentConv.title == "Welcome to RAIHAN AI")) {
                repo.renameConversation(convId, trimmed.take(40))
            }

            val attachName = _attachedFileName.value
            val attachBody = attachedFileContent
            clearAttachment()

            val fullPrompt = if (!attachName.isNullOrBlank() && !attachBody.isNullOrBlank()) {
                "$trimmed\n\n--- Attached file: $attachName ---\n$attachBody"
            } else trimmed

            val userMsg = ChatMessage(
                id = UUID.randomUUID().toString(),
                conversationId = convId,
                role = MessageRole.USER,
                content = fullPrompt,
                attachmentName = attachName
            )
            repo.saveMessage(userMsg)

            _isBusy.value = true
            _agentStatusText.value = "Connecting to ${repo.prefs.selectedModel}..."
            val assistantMsgId = UUID.randomUUID().toString()

            try {
                val history = repo.buildGeminiHistory(convId)
                val project = activeProject.value
                val memory = if (repo.prefs.memoryEnabled) repo.getRelevantMemory(project?.id) else emptyList()

                if (_agentMode.value && project != null) {
                    val toolRecords = mutableListOf<ToolExecutionRecord>()
                    val result = repo.agentEngine.runAutonomousTurn(
                        model = repo.prefs.selectedModel,
                        conversationHistory = history,
                        activeProject = project,
                        memoryItems = memory,
                        onStatus = { status -> _agentStatusText.value = status },
                        onToolExecuted = { rec ->
                            toolRecords.add(rec)
                            _streamingMessage.value = ChatMessage(
                                id = assistantMsgId,
                                conversationId = convId,
                                role = MessageRole.ASSISTANT,
                                content = "Running autonomous plan...",
                                isStreaming = true,
                                toolCalls = toolRecords.toList()
                            )
                            refreshWorkspaceFiles(project)
                        },
                        requestApproval = { req ->
                            val deferred = CompletableDeferred<Boolean>()
                            approvalDeferred = deferred
                            _pendingApproval.value = req
                            try {
                                deferred.await()
                            } finally {
                                _pendingApproval.value = null
                                approvalDeferred = null
                            }
                        }
                    )
                    val saved = ChatMessage(
                        id = assistantMsgId,
                        conversationId = convId,
                        role = MessageRole.ASSISTANT,
                        content = result.finalText,
                        toolCalls = result.toolRecords
                    )
                    _streamingMessage.value = null
                    repo.saveMessage(saved)
                    refreshWorkspaceFiles(project)
                    if (repo.prefs.ttsEnabled) voice.speak(saved.content, repo.prefs.language)
                } else {
                    val sys = repo.agentEngine.buildSystemPrompt(project, memory, agentMode = false)
                    val acc = StringBuilder()
                    val finalText = repo.geminiClient.streamChat(
                        model = repo.prefs.selectedModel,
                        systemInstruction = sys,
                        contents = history,
                        onDelta = { delta ->
                            acc.append(delta)
                            _streamingMessage.value = ChatMessage(
                                id = assistantMsgId,
                                conversationId = convId,
                                role = MessageRole.ASSISTANT,
                                content = acc.toString(),
                                isStreaming = true
                            )
                        }
                    )
                    val saved = ChatMessage(
                        id = assistantMsgId,
                        conversationId = convId,
                        role = MessageRole.ASSISTANT,
                        content = finalText.ifBlank { acc.toString() }
                    )
                    _streamingMessage.value = null
                    repo.saveMessage(saved)
                    if (repo.prefs.ttsEnabled) voice.speak(saved.content, repo.prefs.language)
                }
            } catch (e: Exception) {
                _streamingMessage.value = null
                val errMsg = ChatMessage(
                    id = assistantMsgId,
                    conversationId = convId,
                    role = MessageRole.ASSISTANT,
                    content = e.message ?: "Unexpected error communicating with Gemini.",
                    isError = true
                )
                repo.saveMessage(errMsg)
            } finally {
                _isBusy.value = false
                _agentStatusText.value = ""
            }
        }
    }

    fun resolveApproval(approved: Boolean) {
        approvalDeferred?.complete(approved)
    }

    fun stopGeneration() {
        activeChatJob?.cancel()
        activeChatJob = null
        _streamingMessage.value = null
        _isBusy.value = false
        _agentStatusText.value = ""
    }

    // ---- Voice ----
    fun startVoiceInput(onText: (String) -> Unit) {
        voice.startListening(
            language = repo.prefs.language,
            onPartial = { onText(it) },
            onResult = { onText(it) },
            onError = { showBanner(it) }
        )
    }

    fun stopVoiceInput() = voice.stopListening()
    fun speakMessage(text: String) = voice.speak(text, repo.prefs.language)
    fun stopSpeaking() = voice.stopSpeaking()

    // ---- Projects & Workspace ----
    fun createProject(name: String, description: String, type: ProjectType, openWorkspace: Boolean = true) {
        viewModelScope.launch {
            val proj = repo.createProject(name, description, type)
            _activeProjectId.value = proj.id
            _editorTabs.value = emptyList()
            _activeTabPath.value = null
            refreshWorkspaceFiles(proj)
            showBanner("Created project: ${proj.name}")
            if (openWorkspace) _currentScreen.value = AppScreen.Workspace
        }
    }

    fun selectProject(project: Project, openWorkspace: Boolean = true) {
        _activeProjectId.value = project.id
        _editorTabs.value = emptyList()
        _activeTabPath.value = null
        refreshWorkspaceFiles(project)
        if (openWorkspace) _currentScreen.value = AppScreen.Workspace
    }

    fun renameProject(project: Project, newName: String) {
        viewModelScope.launch { repo.renameProject(project, newName) }
    }

    fun deleteProject(project: Project) {
        viewModelScope.launch {
            repo.deleteProject(project)
            if (_activeProjectId.value == project.id) _activeProjectId.value = null
            showBanner("Deleted project: ${project.name}")
        }
    }

    fun refreshWorkspaceFiles(project: Project? = activeProject.value) {
        val p = project ?: return
        _workspaceFiles.value = runCatching { workspace.listFiles(p.rootPath) }.getOrDefault(emptyList())
    }

    fun openFileInEditor(relativePath: String) {
        val proj = activeProject.value ?: return
        val existing = _editorTabs.value.firstOrNull { it.relativePath == relativePath }
        if (existing != null) {
            _activeTabPath.value = relativePath
            _currentScreen.value = AppScreen.CodeEditor
            return
        }
        runCatching {
            val content = workspace.readFile(proj.rootPath, relativePath)
            _editorTabs.value = _editorTabs.value + EditorTab(relativePath, content, content)
            _activeTabPath.value = relativePath
            _currentScreen.value = AppScreen.CodeEditor
        }.onFailure {
            showBanner("Cannot open file: ${it.message}")
        }
    }

    fun selectTab(path: String) {
        _activeTabPath.value = path
    }

    fun closeTab(path: String) {
        val updated = _editorTabs.value.filterNot { it.relativePath == path }
        _editorTabs.value = updated
        if (_activeTabPath.value == path) _activeTabPath.value = updated.lastOrNull()?.relativePath
    }

    fun updateActiveTabContent(newContent: String) {
        val path = _activeTabPath.value ?: return
        _editorTabs.value = _editorTabs.value.map {
            if (it.relativePath == path) it.copy(content = newContent) else it
        }
    }

    fun saveActiveTab() {
        val proj = activeProject.value ?: return
        val path = _activeTabPath.value ?: return
        val tab = _editorTabs.value.firstOrNull { it.relativePath == path } ?: return
        runCatching {
            workspace.writeFile(proj.rootPath, tab.relativePath, tab.content)
            _editorTabs.value = _editorTabs.value.map {
                if (it.relativePath == path) it.copy(originalContent = it.content) else it
            }
            refreshWorkspaceFiles(proj)
            showBanner("Saved ${tab.fileName}")
        }.onFailure {
            showBanner("Save failed: ${it.message}")
        }
    }

    fun replaceInActiveTab(find: String, replace: String) {
        if (find.isEmpty()) return
        val path = _activeTabPath.value ?: return
        _editorTabs.value = _editorTabs.value.map {
            if (it.relativePath == path) it.copy(content = it.content.replace(find, replace)) else it
        }
    }

    fun createWorkspaceFile(relativePath: String) {
        val proj = activeProject.value ?: return
        runCatching {
            workspace.writeFile(proj.rootPath, relativePath.trim(), "")
            refreshWorkspaceFiles(proj)
            openFileInEditor(relativePath.trim())
        }.onFailure { showBanner("Create failed: ${it.message}") }
    }

    fun deleteWorkspaceFile(relativePath: String) {
        val proj = activeProject.value ?: return
        runCatching {
            workspace.deletePath(proj.rootPath, relativePath)
            closeTab(relativePath)
            refreshWorkspaceFiles(proj)
            showBanner("Deleted $relativePath")
        }.onFailure { showBanner("Delete failed: ${it.message}") }
    }

    fun findPreviewHtmlFile(): File? =
        activeProject.value?.let { workspace.findPreviewHtmlFile(it.rootPath) }

    fun shareExportZip(context: Context, project: Project) {
        viewModelScope.launch {
            runCatching {
                val zip = repo.exportProjectZip(project)
                shareFile(context, zip, "application/zip", "Export ${project.name} ZIP")
                showBanner("Exported ${zip.name}")
            }.onFailure {
                showBanner("ZIP export failed: ${it.message}")
            }
        }
    }

    fun shareFile(context: Context, file: File, mime: String, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    // ---- Terminal (real isolated cloud backend) ----
    fun runTerminalCommand(command: String) {
        val cmd = command.trim()
        if (cmd.isEmpty()) return
        val proj = activeProject.value
        val entryId = UUID.randomUUID().toString()
        val running = TerminalEntry(entryId, cmd, "Executing...", isRunning = true)
        _terminalEntries.value = _terminalEntries.value + running

        if (!repo.backendClient.isConfigured) {
            _terminalEntries.value = _terminalEntries.value.map {
                if (it.id == entryId) it.copy(
                    output = "Not connected: Cloud Linux Backend URL is not configured in Settings.\nCommands are only executed inside an isolated Linux container, never on the Android host.",
                    exitCode = -1,
                    isRunning = false
                ) else it
            }
            return
        }

        viewModelScope.launch {
            val res = repo.backendClient.executeTerminalCommand(proj?.id ?: "default", cmd)
            _runningTerminalTaskId.value = res.taskId
            _terminalEntries.value = _terminalEntries.value.map {
                if (it.id == entryId) it.copy(
                    output = res.output,
                    exitCode = res.exitCode,
                    isRunning = false
                ) else it
            }
            _runningTerminalTaskId.value = null
        }
    }

    fun stopRunningTerminalTask() {
        val id = _runningTerminalTaskId.value ?: return
        viewModelScope.launch {
            val (_, msg) = repo.backendClient.stopTerminalTask(id)
            showBanner(msg)
            _runningTerminalTaskId.value = null
        }
    }

    fun clearTerminal() {
        _terminalEntries.value = emptyList()
    }

    // ---- Cloud Android APK Build ----
    fun startCloudApkBuild(target: String = "debug-apk") {
        val proj = activeProject.value ?: run {
            showBanner("Select or create a project first.")
            return
        }
        if (!repo.backendClient.isConfigured) {
            showBanner("Configure Cloud Build Backend URL in Settings before running an APK build.")
            return
        }
        activeBuildPollJob?.cancel()
        activeBuildPollJob = viewModelScope.launch {
            try {
                val zip = repo.exportProjectZip(proj)
                val submit = repo.backendClient.submitCloudBuild(proj.id, zip, target)
                val job = BuildJob(
                    id = submit.jobId.ifBlank { UUID.randomUUID().toString() },
                    projectId = proj.id,
                    target = target,
                    status = submit.status,
                    progress = submit.progress,
                    logs = submit.logs,
                    errorSummary = submit.errorSummary,
                    artifactUrl = submit.artifactUrl,
                    createdAt = System.currentTimeMillis()
                )
                repo.saveBuildJob(job)

                var current = job
                while (current.status in setOf(
                        BuildStatus.QUEUED,
                        BuildStatus.VALIDATING,
                        BuildStatus.BUILDING,
                        BuildStatus.ANALYZING_ERRORS
                    )
                ) {
                    delay(2000)
                    val polled = repo.backendClient.pollBuildStatus(current.id)
                    current = current.copy(
                        status = polled.status,
                        progress = polled.progress,
                        logs = polled.logs,
                        errorSummary = polled.errorSummary,
                        artifactUrl = polled.artifactUrl,
                        finishedAt = if (polled.status in setOf(BuildStatus.SUCCEEDED, BuildStatus.FAILED, BuildStatus.CANCELLED))
                            System.currentTimeMillis() else null
                    )
                    repo.saveBuildJob(current)
                }
                showBanner("Build finished: ${current.status}")
            } catch (e: Exception) {
                repo.saveBuildJob(
                    BuildJob(
                        id = UUID.randomUUID().toString(),
                        projectId = proj.id,
                        target = target,
                        status = BuildStatus.FAILED,
                        progress = 0,
                        logs = e.message ?: "Build submission failed.",
                        errorSummary = e.message,
                        createdAt = System.currentTimeMillis(),
                        finishedAt = System.currentTimeMillis()
                    )
                )
                showBanner("Build failed: ${e.message}")
            }
        }
    }

    fun downloadAndShareApk(context: Context, job: BuildJob) {
        val url = job.artifactUrl ?: return
        viewModelScope.launch {
            runCatching {
                val outFile = File(workspace.getExportsDir(), "raihan-build-${job.id.take(8)}.apk")
                repo.backendClient.downloadBuildArtifact(url, outFile)
                repo.saveBuildJob(job.copy(localArtifactPath = outFile.absolutePath))
                shareFile(context, outFile, "application/vnd.android.package-archive", "Share Built APK")
            }.onFailure {
                showBanner("APK download failed: ${it.message}")
            }
        }
    }

    fun askAiToFixBuildError(job: BuildJob) {
        val prompt = buildString {
            appendLine("Analyze this Android build failure and fix the files in my active workspace:")
            if (!job.errorSummary.isNullOrBlank()) appendLine("Error summary: ${job.errorSummary}")
            appendLine("Build logs:")
            appendLine(job.logs.takeLast(3500))
        }
        _currentScreen.value = AppScreen.Chat
        _agentMode.value = true
        sendMessage(prompt)
    }

    // ---- GitHub OAuth & Push ----
    fun completeGitHubOAuth(code: String) {
        viewModelScope.launch {
            runCatching {
                val status = repo.backendClient.exchangeGitHubOAuthCode(code)
                refreshSettings()
                showBanner("GitHub connected as ${status.username ?: "user"}")
            }.onFailure {
                showBanner("GitHub OAuth failed: ${it.message}")
            }
        }
    }

    fun pushActiveProjectToGitHub(repoName: String, isPrivate: Boolean, commitMsg: String) {
        val proj = activeProject.value ?: return
        if (!repo.backendClient.isConfigured) {
            showBanner("Configure Backend URL in Settings for GitHub push.")
            return
        }
        viewModelScope.launch {
            val zip = repo.exportProjectZip(proj)
            val res = repo.backendClient.createAndPushGitHubRepo(repoName, proj.description, isPrivate, commitMsg, zip)
            showBanner(if (res.ok) "${res.message} ${res.repoUrl.orEmpty()}" else "GitHub push failed: ${res.message}")
        }
    }

    fun disconnectGitHub() {
        repo.secureStore.clearGitHub()
        refreshSettings()
        showBanner("Disconnected GitHub.")
    }

    // ---- Settings, API Key, Firebase, Memory ----
    fun refreshSettings() {
        _settings.value = repo.readSettings()
    }

    fun saveGeminiApiKey(key: String) {
        repo.secureStore.geminiApiKey = key
        refreshSettings()
        showBanner("Gemini API key saved securely (AES-256 encrypted).")
    }

    fun deleteGeminiApiKey() {
        repo.secureStore.deleteGeminiApiKey()
        refreshSettings()
        showBanner("Gemini API key deleted.")
    }

    fun testGeminiConnection() {
        viewModelScope.launch {
            showBanner("Testing connection to ${repo.prefs.selectedModel}...")
            val result = repo.geminiClient.testConnection(repo.prefs.selectedModel)
            showBanner(result.message)
        }
    }

    fun testBackendHealth() {
        viewModelScope.launch {
            val (_, msg) = repo.backendClient.healthCheck()
            showBanner(msg)
        }
    }

    fun setModel(modelId: String) {
        repo.prefs.selectedModel = modelId
        refreshSettings()
    }

    fun setTheme(mode: ThemeMode) {
        repo.prefs.themeMode = mode
        refreshSettings()
    }

    fun setLanguage(lang: AppLanguage) {
        repo.prefs.language = lang
        refreshSettings()
    }

    fun setTtsEnabled(enabled: Boolean) {
        repo.prefs.ttsEnabled = enabled
        if (!enabled) voice.stopSpeaking()
        refreshSettings()
    }

    fun setBackendUrl(url: String) {
        repo.prefs.backendUrl = url
        refreshSettings()
    }

    fun setUseBackendProxy(enabled: Boolean) {
        repo.prefs.useBackendProxyForGemini = enabled
        refreshSettings()
    }

    fun setFirebaseWebApiKey(key: String) {
        repo.secureStore.firebaseWebApiKey = key
        refreshSettings()
    }

    fun setGitHubClientId(id: String) {
        repo.prefs.githubClientId = id
        refreshSettings()
    }

    fun setMemoryEnabled(enabled: Boolean) {
        repo.prefs.memoryEnabled = enabled
        refreshSettings()
    }

    fun setRequireApproval(enabled: Boolean) {
        repo.prefs.requireApprovalForDestructiveOps = enabled
        refreshSettings()
    }

    fun firebaseSignIn(email: String, password: String) {
        viewModelScope.launch {
            repo.firebaseAuth.signIn(email, password)
                .onSuccess {
                    refreshSettings()
                    showBanner("Signed in as ${it.email}")
                }
                .onFailure { showBanner("Firebase sign-in failed: ${it.message}") }
        }
    }

    fun firebaseSignUp(email: String, password: String) {
        viewModelScope.launch {
            repo.firebaseAuth.signUp(email, password)
                .onSuccess {
                    refreshSettings()
                    showBanner("Account created: ${it.email}")
                }
                .onFailure { showBanner("Firebase sign-up failed: ${it.message}") }
        }
    }

    fun firebaseSignOut() {
        repo.firebaseAuth.signOut()
        refreshSettings()
        showBanner("Signed out of Firebase.")
    }

    fun addMemory(key: String, value: String, projectOnly: Boolean) {
        viewModelScope.launch {
            repo.addMemory(if (projectOnly) activeProject.value?.id else null, key, value)
            showBanner("Saved memory item.")
        }
    }

    fun deleteMemory(id: String) {
        viewModelScope.launch { repo.deleteMemory(id) }
    }

    fun clearAllMemory() {
        viewModelScope.launch {
            repo.clearAllMemory()
            showBanner("Cleared all stored memory.")
        }
    }
}

class MainViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return MainViewModel(container) as T
    }
}
