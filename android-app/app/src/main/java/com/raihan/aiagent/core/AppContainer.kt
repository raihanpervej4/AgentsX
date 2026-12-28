package com.raihan.aiagent.core

import android.content.Context
import com.raihan.aiagent.data.local.RaihanDatabase
import com.raihan.aiagent.data.remote.BackendClient
import com.raihan.aiagent.data.remote.FirebaseAuthHelper
import com.raihan.aiagent.data.remote.GeminiClient
import com.raihan.aiagent.data.repository.RaihanRepository
import com.raihan.aiagent.data.workspace.ProjectWorkspaceManager
import com.raihan.aiagent.domain.agent.AgentEngine
import com.raihan.aiagent.voice.VoiceManager

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database = RaihanDatabase.getInstance(appContext)
    val secureStore = SecureStore(appContext)
    val prefs = PreferencesStore(appContext)
    val workspaceManager = ProjectWorkspaceManager(appContext)
    val geminiClient = GeminiClient(secureStore, prefs)
    val backendClient = BackendClient(secureStore, prefs)
    val firebaseAuth = FirebaseAuthHelper(secureStore)
    val agentEngine = AgentEngine(geminiClient, workspaceManager, backendClient, prefs)
    val voiceManager = VoiceManager(appContext)
    val repository = RaihanRepository(
        db = database,
        secureStore = secureStore,
        prefs = prefs,
        workspaceManager = workspaceManager,
        geminiClient = geminiClient,
        backendClient = backendClient,
        firebaseAuth = firebaseAuth,
        agentEngine = agentEngine
    )
}
