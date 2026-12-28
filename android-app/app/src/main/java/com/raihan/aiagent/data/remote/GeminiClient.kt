package com.raihan.aiagent.data.remote

import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.raihan.aiagent.core.PreferencesStore
import com.raihan.aiagent.core.SecureStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

data class GeminiFunctionCall(
    val name: String,
    val args: JsonObject
)

data class GeminiTurnResult(
    val text: String,
    val functionCalls: List<GeminiFunctionCall>,
    val rawModelParts: JsonArray,
    val finishReason: String? = null
)

data class ApiTestResult(
    val success: Boolean,
    val message: String,
    val latencyMs: Long
)

/**
 * Real Google Gemini REST & SSE Streaming client supporting:
 * - Natural chat streaming (Bengali, Hindi, English)
 * - Function/Tool calling for Autonomous AI Agent Mode
 * - Multi-model switching
 * - Optional secure backend proxy (so production API keys stay server-side)
 * - Real API connection testing and detailed error reporting
 */
class GeminiClient(
    private val secureStore: SecureStore,
    private val prefs: PreferencesStore
) {
    private val gson = Gson()
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private fun resolveEndpoint(model: String, stream: Boolean): Pair<String, Map<String, String>> {
        val useProxy = prefs.useBackendProxyForGemini && prefs.backendUrl.isNotBlank()
        if (useProxy) {
            val action = if (stream) "stream" else "generate"
            val url = "${prefs.backendUrl}/api/gemini/$action?model=$model"
            val headers = mutableMapOf<String, String>()
            val token = secureStore.firebaseIdToken.ifBlank { secureStore.backendApiToken }
            if (token.isNotBlank()) headers["Authorization"] = "Bearer $token"
            return url to headers
        }

        val apiKey = secureStore.geminiApiKey
        require(apiKey.isNotBlank()) {
            "No Gemini API key configured. Open Settings -> Gemini API Settings to add your key."
        }
        val method = if (stream) "streamGenerateContent?alt=sse&key=$apiKey" else "generateContent?key=$apiKey"
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:$method"
        return url to emptyMap()
    }

    suspend fun testConnection(model: String = prefs.selectedModel): ApiTestResult =
        withContext(Dispatchers.IO) {
            val start = System.currentTimeMillis()
            try {
                val body = JsonObject().apply {
                    add("contents", JsonArray().apply {
                        add(JsonObject().apply {
                            addProperty("role", "user")
                            add("parts", JsonArray().apply {
                                add(JsonObject().apply { addProperty("text", "Reply with OK.") })
                            })
                        })
                    })
                    add("generationConfig", JsonObject().apply {
                        addProperty("maxOutputTokens", 12)
                    })
                }
                val (url, headers) = resolveEndpoint(model, stream = false)
                val reqBuilder = Request.Builder()
                    .url(url)
                    .post(gson.toJson(body).toRequestBody(jsonMedia))
                headers.forEach { (k, v) -> reqBuilder.addHeader(k, v) }

                httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    val latency = System.currentTimeMillis() - start
                    if (!resp.isSuccessful) {
                        val err = extractErrorMessage(raw, resp.code)
                        return@withContext ApiTestResult(false, err, latency)
                    }
                    ApiTestResult(
                        success = true,
                        message = "Connected to $model successfully (${latency} ms)",
                        latencyMs = latency
                    )
                }
            } catch (e: Exception) {
                val latency = System.currentTimeMillis() - start
                ApiTestResult(false, e.message ?: "Connection failed", latency)
            }
        }

    /**
     * Streams plain text responses from Gemini using Server-Sent Events (SSE).
     */
    suspend fun streamChat(
        model: String,
        systemInstruction: String,
        contents: JsonArray,
        onDelta: suspend (String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        val body = JsonObject().apply {
            if (systemInstruction.isNotBlank()) {
                add("systemInstruction", JsonObject().apply {
                    add("parts", JsonArray().apply {
                        add(JsonObject().apply { addProperty("text", systemInstruction) })
                    })
                })
            }
            add("contents", contents)
            add("generationConfig", JsonObject().apply {
                addProperty("temperature", 0.5)
                addProperty("maxOutputTokens", 8192)
            })
        }

        val (url, headers) = resolveEndpoint(model, stream = true)
        val reqBuilder = Request.Builder()
            .url(url)
            .post(gson.toJson(body).toRequestBody(jsonMedia))
        headers.forEach { (k, v) -> reqBuilder.addHeader(k, v) }

        val fullText = StringBuilder()
        httpClient.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) {
                val errBody = resp.body?.string().orEmpty()
                throw IllegalStateException(extractErrorMessage(errBody, resp.code))
            }
            val stream = resp.body?.byteStream()
                ?: throw IllegalStateException("Empty streaming response from Gemini")
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val current = line ?: continue
                    if (!current.startsWith("data:")) continue
                    val payload = current.removePrefix("data:").trim()
                    if (payload.isEmpty() || payload == "[DONE]") continue
                    val chunkText = parseStreamChunkText(payload)
                    if (chunkText.isNotEmpty()) {
                        fullText.append(chunkText)
                        onDelta(chunkText)
                    }
                }
            }
        }
        fullText.toString()
    }

    /**
     * Executes one turn of Gemini tool-calling for Autonomous AI Agent Mode.
     */
    suspend fun generateWithTools(
        model: String,
        systemInstruction: String,
        contents: JsonArray,
        functionDeclarations: JsonArray
    ): GeminiTurnResult = withContext(Dispatchers.IO) {
        val body = JsonObject().apply {
            if (systemInstruction.isNotBlank()) {
                add("systemInstruction", JsonObject().apply {
                    add("parts", JsonArray().apply {
                        add(JsonObject().apply { addProperty("text", systemInstruction) })
                    })
                })
            }
            add("contents", contents)
            if (functionDeclarations.size() > 0) {
                add("tools", JsonArray().apply {
                    add(JsonObject().apply {
                        add("functionDeclarations", functionDeclarations)
                    })
                })
            }
            add("generationConfig", JsonObject().apply {
                addProperty("temperature", 0.3)
                addProperty("maxOutputTokens", 8192)
            })
        }

        val (url, headers) = resolveEndpoint(model, stream = false)
        val reqBuilder = Request.Builder()
            .url(url)
            .post(gson.toJson(body).toRequestBody(jsonMedia))
        headers.forEach { (k, v) -> reqBuilder.addHeader(k, v) }

        httpClient.newCall(reqBuilder.build()).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException(extractErrorMessage(raw, resp.code))
            }
            val root = JsonParser.parseString(raw).asJsonObject
            val candidates = root.getAsJsonArray("candidates")
                ?: throw IllegalStateException("Gemini returned no candidates.")
            if (candidates.size() == 0) {
                throw IllegalStateException("Gemini returned an empty response (possibly blocked by safety filters).")
            }
            val first = candidates[0].asJsonObject
            val finishReason = first.get("finishReason")?.asString
            val parts = first.getAsJsonObject("content")?.getAsJsonArray("parts") ?: JsonArray()

            val textBuilder = StringBuilder()
            val toolCalls = mutableListOf<GeminiFunctionCall>()
            for (el in parts) {
                val part = el.asJsonObject
                if (part.has("text") && !part.get("text").isJsonNull) {
                    textBuilder.append(part.get("text").asString)
                }
                if (part.has("functionCall") && part.get("functionCall").isJsonObject) {
                    val fc = part.getAsJsonObject("functionCall")
                    val name = fc.get("name")?.asString ?: continue
                    val args = if (fc.has("args") && fc.get("args").isJsonObject) {
                        fc.getAsJsonObject("args")
                    } else JsonObject()
                    toolCalls.add(GeminiFunctionCall(name, args))
                }
            }

            GeminiTurnResult(
                text = textBuilder.toString(),
                functionCalls = toolCalls,
                rawModelParts = parts,
                finishReason = finishReason
            )
        }
    }

    private fun parseStreamChunkText(jsonPayload: String): String {
        return try {
            val obj = JsonParser.parseString(jsonPayload).asJsonObject
            val candidates = obj.getAsJsonArray("candidates") ?: return ""
            if (candidates.size() == 0) return ""
            val parts = candidates[0].asJsonObject
                .getAsJsonObject("content")
                ?.getAsJsonArray("parts") ?: return ""
            buildString {
                for (p in parts) {
                    val po = p.asJsonObject
                    if (po.has("text") && !po.get("text").isJsonNull) {
                        append(po.get("text").asString)
                    }
                }
            }
        } catch (_: Exception) {
            ""
        }
    }

    private fun extractErrorMessage(raw: String, code: Int): String {
        return try {
            val obj = JsonParser.parseString(raw).asJsonObject
            val msg = obj.getAsJsonObject("error")?.get("message")?.asString
            if (!msg.isNullOrBlank()) "Gemini API error ($code): $msg"
            else "Gemini API error ($code)"
        } catch (_: Exception) {
            when (code) {
                400 -> "Gemini API error (400): Invalid request or model parameters."
                401, 403 -> "Gemini API error ($code): Invalid or unauthorized API key."
                429 -> "Gemini API error (429): Rate limit exceeded. Please wait and retry."
                in 500..599 -> "Gemini API error ($code): Google service temporarily unavailable."
                else -> "Gemini API error ($code): ${raw.take(240)}"
            }
        }
    }
}
