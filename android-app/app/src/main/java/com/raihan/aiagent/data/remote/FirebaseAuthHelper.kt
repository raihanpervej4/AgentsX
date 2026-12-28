package com.raihan.aiagent.data.remote

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.raihan.aiagent.core.SecureStore
import com.raihan.aiagent.domain.model.FirebaseUserInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * Real Firebase Authentication REST client (Identity Toolkit v1).
 * Works cleanly with the user's Firebase Web API Key entered in Settings —
 * no hardcoded secrets or compile-time crash if google-services.json is absent.
 */
class FirebaseAuthHelper(private val secureStore: SecureStore) {

    private val gson = Gson()
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    fun currentUser(): FirebaseUserInfo? {
        val uid = secureStore.firebaseUid
        val email = secureStore.firebaseEmail
        return if (uid.isNotBlank() && email.isNotBlank()) FirebaseUserInfo(uid, email) else null
    }

    suspend fun signIn(email: String, password: String): Result<FirebaseUserInfo> =
        authenticate("accounts:signInWithPassword", email, password)

    suspend fun signUp(email: String, password: String): Result<FirebaseUserInfo> =
        authenticate("accounts:signUp", email, password)

    fun signOut() {
        secureStore.clearFirebaseSession()
    }

    private suspend fun authenticate(
        action: String,
        email: String,
        password: String
    ): Result<FirebaseUserInfo> = withContext(Dispatchers.IO) {
        try {
            val apiKey = secureStore.firebaseWebApiKey
            if (apiKey.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("Add your Firebase Web API Key in Settings first.")
                )
            }
            val payload = JsonObject().apply {
                addProperty("email", email.trim())
                addProperty("password", password)
                addProperty("returnSecureToken", true)
            }
            val req = Request.Builder()
                .url("https://identitytoolkit.googleapis.com/v1/$action?key=$apiKey")
                .post(gson.toJson(payload).toRequestBody(jsonMedia))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val msg = runCatching {
                        JsonParser.parseString(raw).asJsonObject
                            .getAsJsonObject("error")?.get("message")?.asString
                    }.getOrNull() ?: "Firebase auth error (HTTP ${resp.code})"
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                val obj = JsonParser.parseString(raw).asJsonObject
                val uid = obj.get("localId").asString
                val idToken = obj.get("idToken").asString
                val refreshToken = obj.get("refreshToken").asString
                val userEmail = obj.get("email")?.asString ?: email.trim()

                secureStore.firebaseUid = uid
                secureStore.firebaseEmail = userEmail
                secureStore.firebaseIdToken = idToken
                secureStore.firebaseRefreshToken = refreshToken
                Result.success(FirebaseUserInfo(uid, userEmail))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
