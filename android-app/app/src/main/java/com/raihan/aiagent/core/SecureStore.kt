package com.raihan.aiagent.core

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Hardware-backed encrypted key-value store for sensitive credentials
 * (Gemini API key, GitHub token, Firebase ID token, backend bearer token).
 * Never logs or exposes plaintext secrets.
 */
class SecureStore(context: Context) {

    private val prefs: SharedPreferences = run {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "raihan_secure_vault",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    var geminiApiKey: String
        get() = prefs.getString(KEY_GEMINI_API, "") ?: ""
        set(value) = prefs.edit().putString(KEY_GEMINI_API, value.trim()).apply()

    fun deleteGeminiApiKey() {
        prefs.edit().remove(KEY_GEMINI_API).apply()
    }

    fun maskedGeminiApiKey(): String {
        val key = geminiApiKey
        if (key.isBlank()) return ""
        return if (key.length <= 8) "••••••••" else "${key.take(4)}••••••${key.takeLast(4)}"
    }

    var githubAccessToken: String
        get() = prefs.getString(KEY_GITHUB_TOKEN, "") ?: ""
        set(value) = prefs.edit().putString(KEY_GITHUB_TOKEN, value.trim()).apply()

    var githubUsername: String
        get() = prefs.getString(KEY_GITHUB_USER, "") ?: ""
        set(value) = prefs.edit().putString(KEY_GITHUB_USER, value.trim()).apply()

    fun clearGitHub() {
        prefs.edit()
            .remove(KEY_GITHUB_TOKEN)
            .remove(KEY_GITHUB_USER)
            .apply()
    }

    var firebaseIdToken: String
        get() = prefs.getString(KEY_FIREBASE_TOKEN, "") ?: ""
        set(value) = prefs.edit().putString(KEY_FIREBASE_TOKEN, value.trim()).apply()

    var firebaseRefreshToken: String
        get() = prefs.getString(KEY_FIREBASE_REFRESH, "") ?: ""
        set(value) = prefs.edit().putString(KEY_FIREBASE_REFRESH, value.trim()).apply()

    var firebaseUid: String
        get() = prefs.getString(KEY_FIREBASE_UID, "") ?: ""
        set(value) = prefs.edit().putString(KEY_FIREBASE_UID, value.trim()).apply()

    var firebaseEmail: String
        get() = prefs.getString(KEY_FIREBASE_EMAIL, "") ?: ""
        set(value) = prefs.edit().putString(KEY_FIREBASE_EMAIL, value.trim()).apply()

    fun clearFirebaseSession() {
        prefs.edit()
            .remove(KEY_FIREBASE_TOKEN)
            .remove(KEY_FIREBASE_REFRESH)
            .remove(KEY_FIREBASE_UID)
            .remove(KEY_FIREBASE_EMAIL)
            .apply()
    }

    var firebaseWebApiKey: String
        get() = prefs.getString(KEY_FIREBASE_WEB_API, "") ?: ""
        set(value) = prefs.edit().putString(KEY_FIREBASE_WEB_API, value.trim()).apply()

    var backendApiToken: String
        get() = prefs.getString(KEY_BACKEND_TOKEN, "") ?: ""
        set(value) = prefs.edit().putString(KEY_BACKEND_TOKEN, value.trim()).apply()

    fun clearAllSecrets() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val KEY_GEMINI_API = "gemini_api_key"
        private const val KEY_GITHUB_TOKEN = "github_access_token"
        private const val KEY_GITHUB_USER = "github_username"
        private const val KEY_FIREBASE_TOKEN = "firebase_id_token"
        private const val KEY_FIREBASE_REFRESH = "firebase_refresh_token"
        private const val KEY_FIREBASE_UID = "firebase_uid"
        private const val KEY_FIREBASE_EMAIL = "firebase_email"
        private const val KEY_FIREBASE_WEB_API = "firebase_web_api_key"
        private const val KEY_BACKEND_TOKEN = "backend_api_token"
    }
}
