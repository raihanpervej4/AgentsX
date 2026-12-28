package com.raihan.aiagent.data.remote

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.raihan.aiagent.core.PreferencesStore
import com.raihan.aiagent.core.SecureStore
import com.raihan.aiagent.domain.model.BuildStatus
import com.raihan.aiagent.domain.model.GitHubStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class TerminalCommandResult(
    val ok: Boolean,
    val taskId: String?,
    val output: String,
    val exitCode: Int?
)

data class CloudBuildStatusResponse(
    val jobId: String,
    val status: BuildStatus,
    val progress: Int,
    val logs: String,
    val errorSummary: String?,
    val artifactUrl: String?
)

data class GitHubOperationResult(
    val ok: Boolean,
    val message: String,
    val repoUrl: String? = null
)

/**
 * Real HTTP client for the RAIHAN Node.js/TypeScript backend:
 * - Isolated Linux terminal command execution & task cancellation
 * - Cloud Android APK/AAB build pipeline (ZIP upload, status polling, log capture, APK download)
 * - GitHub OAuth & repo create/push/pull operations
 *
 * Never fakes responses: if Backend URL is not configured or unreachable, returns a clear error.
 */
class BackendClient(
    private val secureStore: SecureStore,
    private val prefs: PreferencesStore
) {
    private val gson = Gson()
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    val isConfigured: Boolean
        get() = prefs.backendUrl.isNotBlank()

    private fun baseUrl(): String {
        val url = prefs.backendUrl.trim().trimEnd('/')
        require(url.isNotBlank()) {
            "Backend server URL is not configured. Open Settings -> Cloud Build & Backend to set your server URL."
        }
        return url
    }

    private fun Request.Builder.withAuth(): Request.Builder {
        val token = secureStore.firebaseIdToken.ifBlank { secureStore.backendApiToken }
        if (token.isNotBlank()) {
            addHeader("Authorization", "Bearer $token")
        }
        val gh = secureStore.githubAccessToken
        if (gh.isNotBlank()) {
            addHeader("X-GitHub-Token", gh)
        }
        return this
    }

    suspend fun healthCheck(): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url("${baseUrl()}/api/health").get().withAuth().build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext false to "Backend returned HTTP ${resp.code}: ${raw.take(180)}"
                }
                val obj = runCatching { JsonParser.parseString(raw).asJsonObject }.getOrNull()
                val mode = obj?.get("executionMode")?.asString ?: "unknown"
                val androidSdk = obj?.get("androidSdkAvailable")?.asBoolean ?: false
                true to "Online • mode=$mode • AndroidSDK=${if (androidSdk) "ready" else "missing"}"
            }
        } catch (e: Exception) {
            false to (e.message ?: "Unable to reach backend server")
        }
    }

    suspend fun executeTerminalCommand(
        projectId: String,
        command: String
    ): TerminalCommandResult = withContext(Dispatchers.IO) {
        try {
            val payload = JsonObject().apply {
                addProperty("projectId", projectId)
                addProperty("command", command)
            }
            val req = Request.Builder()
                .url("${baseUrl()}/api/terminal/exec")
                .post(gson.toJson(payload).toRequestBody(jsonMedia))
                .withAuth()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val msg = parseMsg(raw) ?: "HTTP ${resp.code}"
                    return@withContext TerminalCommandResult(false, null, msg, resp.code)
                }
                val obj = JsonParser.parseString(raw).asJsonObject
                val stdout = obj.get("stdout")?.asString.orEmpty()
                val stderr = obj.get("stderr")?.asString.orEmpty()
                val combined = buildString {
                    if (stdout.isNotBlank()) append(stdout)
                    if (stderr.isNotBlank()) {
                        if (isNotEmpty()) append("\n")
                        append(stderr)
                    }
                }
                TerminalCommandResult(
                    ok = (obj.get("exitCode")?.asInt ?: 1) == 0,
                    taskId = obj.get("taskId")?.asString,
                    output = combined.ifBlank { "(no output)" },
                    exitCode = obj.get("exitCode")?.asInt
                )
            }
        } catch (e: Exception) {
            TerminalCommandResult(false, null, e.message ?: "Terminal request failed", null)
        }
    }

    suspend fun stopTerminalTask(taskId: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        try {
            val payload = JsonObject().apply { addProperty("taskId", taskId) }
            val req = Request.Builder()
                .url("${baseUrl()}/api/terminal/stop")
                .post(gson.toJson(payload).toRequestBody(jsonMedia))
                .withAuth()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (resp.isSuccessful) true to "Stop signal sent."
                else false to (parseMsg(raw) ?: "HTTP ${resp.code}")
            }
        } catch (e: Exception) {
            false to (e.message ?: "Failed to stop task")
        }
    }

    suspend fun submitCloudBuild(
        projectId: String,
        projectZip: File,
        target: String
    ): CloudBuildStatusResponse = withContext(Dispatchers.IO) {
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("projectId", projectId)
            .addFormDataPart("target", target)
            .addFormDataPart(
                "projectZip",
                projectZip.name,
                projectZip.asRequestBody("application/zip".toMediaType())
            )
            .build()

        val req = Request.Builder()
            .url("${baseUrl()}/api/build/android")
            .post(multipart)
            .withAuth()
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException(parseMsg(raw) ?: "Cloud build submission failed (HTTP ${resp.code})")
            }
            parseBuildResponse(raw)
        }
    }

    suspend fun pollBuildStatus(jobId: String): CloudBuildStatusResponse = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("${baseUrl()}/api/build/$jobId")
            .get()
            .withAuth()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException(parseMsg(raw) ?: "Failed to poll build status (HTTP ${resp.code})")
            }
            parseBuildResponse(raw)
        }
    }

    suspend fun downloadBuildArtifact(artifactUrl: String, destFile: File): File =
        withContext(Dispatchers.IO) {
            val fullUrl = if (artifactUrl.startsWith("http")) artifactUrl else "${baseUrl()}$artifactUrl"
            val req = Request.Builder().url(fullUrl).get().withAuth().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("APK download failed (HTTP ${resp.code})")
                }
                destFile.parentFile?.mkdirs()
                resp.body?.byteStream()?.use { input ->
                    FileOutputStream(destFile).use { output -> input.copyTo(output) }
                } ?: throw IllegalStateException("Empty artifact stream")
                destFile
            }
        }

    suspend fun exchangeGitHubOAuthCode(code: String): GitHubStatus = withContext(Dispatchers.IO) {
        val payload = JsonObject().apply { addProperty("code", code) }
        val req = Request.Builder()
            .url("${baseUrl()}/api/github/oauth/exchange")
            .post(gson.toJson(payload).toRequestBody(jsonMedia))
            .withAuth()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException(parseMsg(raw) ?: "GitHub OAuth failed (HTTP ${resp.code})")
            }
            val obj = JsonParser.parseString(raw).asJsonObject
            val token = obj.get("accessToken")?.asString.orEmpty()
            val username = obj.get("username")?.asString.orEmpty()
            val avatar = obj.get("avatarUrl")?.asString
            if (token.isNotBlank()) {
                secureStore.githubAccessToken = token
                secureStore.githubUsername = username
            }
            GitHubStatus(connected = token.isNotBlank(), username = username, avatarUrl = avatar)
        }
    }

    suspend fun createAndPushGitHubRepo(
        repoName: String,
        description: String,
        isPrivate: Boolean,
        commitMessage: String,
        projectZip: File
    ): GitHubOperationResult = withContext(Dispatchers.IO) {
        try {
            val multipart = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("repoName", repoName)
                .addFormDataPart("description", description)
                .addFormDataPart("private", isPrivate.toString())
                .addFormDataPart("commitMessage", commitMessage)
                .addFormDataPart(
                    "projectZip",
                    projectZip.name,
                    projectZip.asRequestBody("application/zip".toMediaType())
                )
                .build()
            val req = Request.Builder()
                .url("${baseUrl()}/api/github/push-zip")
                .post(multipart)
                .withAuth()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext GitHubOperationResult(false, parseMsg(raw) ?: "HTTP ${resp.code}")
                }
                val obj = JsonParser.parseString(raw).asJsonObject
                GitHubOperationResult(
                    ok = true,
                    message = obj.get("message")?.asString ?: "Pushed to GitHub successfully.",
                    repoUrl = obj.get("repoUrl")?.asString
                )
            }
        } catch (e: Exception) {
            GitHubOperationResult(false, e.message ?: "GitHub push failed")
        }
    }

    private fun parseBuildResponse(raw: String): CloudBuildStatusResponse {
        val obj = JsonParser.parseString(raw).asJsonObject
        val statusStr = obj.get("status")?.asString ?: "FAILED"
        val status = runCatching { BuildStatus.valueOf(statusStr.uppercase()) }
            .getOrDefault(BuildStatus.FAILED)
        return CloudBuildStatusResponse(
            jobId = obj.get("jobId")?.asString ?: "",
            status = status,
            progress = obj.get("progress")?.asInt ?: 0,
            logs = obj.get("logs")?.asString.orEmpty(),
            errorSummary = obj.get("errorSummary")?.asString,
            artifactUrl = obj.get("artifactUrl")?.asString
        )
    }

    private fun parseMsg(raw: String): String? = runCatching {
        val obj = JsonParser.parseString(raw).asJsonObject
        obj.get("error")?.asString ?: obj.get("message")?.asString
    }.getOrNull()
}
