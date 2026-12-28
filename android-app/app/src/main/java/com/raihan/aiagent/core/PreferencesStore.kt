package com.raihan.aiagent.core

import android.content.Context
import com.raihan.aiagent.BuildConfig
import com.raihan.aiagent.domain.model.AppLanguage
import com.raihan.aiagent.domain.model.ThemeMode

class PreferencesStore(context: Context) {

    private val prefs = context.getSharedPreferences("raihan_prefs", Context.MODE_PRIVATE)

    var selectedModel: String
        get() = prefs.getString(KEY_MODEL, "gemini-2.5-flash") ?: "gemini-2.5-flash"
        set(value) = prefs.edit().putString(KEY_MODEL, value).apply()

    var themeMode: ThemeMode
        get() = runCatching {
            ThemeMode.valueOf(prefs.getString(KEY_THEME, ThemeMode.DARK.name) ?: ThemeMode.DARK.name)
        }.getOrDefault(ThemeMode.DARK)
        set(value) = prefs.edit().putString(KEY_THEME, value.name).apply()

    var language: AppLanguage
        get() = runCatching {
            AppLanguage.valueOf(prefs.getString(KEY_LANGUAGE, AppLanguage.ENGLISH.name) ?: AppLanguage.ENGLISH.name)
        }.getOrDefault(AppLanguage.ENGLISH)
        set(value) = prefs.edit().putString(KEY_LANGUAGE, value.name).apply()

    var ttsEnabled: Boolean
        get() = prefs.getBoolean(KEY_TTS_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_TTS_ENABLED, value).apply()

    var backendUrl: String
        get() = prefs.getString(KEY_BACKEND_URL, BuildConfig.DEFAULT_BACKEND_URL) ?: ""
        set(value) = prefs.edit().putString(KEY_BACKEND_URL, value.trim().trimEnd('/')).apply()

    var useBackendProxyForGemini: Boolean
        get() = prefs.getBoolean(KEY_USE_PROXY, false)
        set(value) = prefs.edit().putBoolean(KEY_USE_PROXY, value).apply()

    var githubClientId: String
        get() = prefs.getString(KEY_GITHUB_CLIENT_ID, BuildConfig.DEFAULT_GITHUB_CLIENT_ID) ?: ""
        set(value) = prefs.edit().putString(KEY_GITHUB_CLIENT_ID, value.trim()).apply()

    var memoryEnabled: Boolean
        get() = prefs.getBoolean(KEY_MEMORY_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_MEMORY_ENABLED, value).apply()

    var requireApprovalForDestructiveOps: Boolean
        get() = prefs.getBoolean(KEY_REQUIRE_APPROVAL, true)
        set(value) = prefs.edit().putBoolean(KEY_REQUIRE_APPROVAL, value).apply()

    var agentModeEnabled: Boolean
        get() = prefs.getBoolean(KEY_AGENT_MODE, true)
        set(value) = prefs.edit().putBoolean(KEY_AGENT_MODE, value).apply()

    companion object {
        private const val KEY_MODEL = "selected_model"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_LANGUAGE = "app_language"
        private const val KEY_TTS_ENABLED = "tts_enabled"
        private const val KEY_BACKEND_URL = "backend_url"
        private const val KEY_USE_PROXY = "use_backend_proxy_gemini"
        private const val KEY_GITHUB_CLIENT_ID = "github_client_id"
        private const val KEY_MEMORY_ENABLED = "memory_enabled"
        private const val KEY_REQUIRE_APPROVAL = "require_approval_destructive"
        private const val KEY_AGENT_MODE = "agent_mode_enabled"
    }
}
