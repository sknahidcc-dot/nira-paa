package com.nira.assistant.ai

import com.nira.assistant.data.model.AiProviderType
import com.nira.assistant.data.model.SourceReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class GeminiProvider(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()
) : AiProviderClient {

    override val type: AiProviderType = AiProviderType.GEMINI
    private val json = Json { ignoreUnknownKeys = true }
    private val mediaType = "application/json; charset=utf-8".toMediaType()

    override suspend fun generateReply(
        apiKey: String,
        modelId: String,
        systemInstruction: String,
        history: List<AiChatTurn>,
        userPrompt: String,
        enableWebGrounding: Boolean
    ): AiCompletionResult = withContext(Dispatchers.IO) {
        val cleanModel = modelId.trim().ifEmpty { type.defaultModel }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent?key=$apiKey"

        val contentsArray = buildJsonArray {
            history.forEach { turn ->
                add(buildJsonObject {
                    put("role", JsonPrimitive(if (turn.isUser) "user" else "model"))
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", JsonPrimitive(turn.text)) })
                    })
                })
            }
            add(buildJsonObject {
                put("role", JsonPrimitive("user"))
                put("parts", buildJsonArray {
                    add(buildJsonObject { put("text", JsonPrimitive(userPrompt)) })
                })
            })
        }

        val payload = buildJsonObject {
            put("systemInstruction", buildJsonObject {
                put("parts", buildJsonArray {
                    add(buildJsonObject { put("text", JsonPrimitive(systemInstruction)) })
                })
            })
            put("contents", contentsArray)
            if (enableWebGrounding) {
                put("tools", buildJsonArray {
                    add(buildJsonObject {
                        put("google_search", buildJsonObject {})
                    })
                })
            }
        }

        val request = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody(mediaType))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext mapHttpError(response.code, rawBody)
                }

                val root = json.parseToJsonElement(rawBody).jsonObject
                val candidates = root["candidates"]?.jsonArray ?: JsonArray(emptyList())
                val first = candidates.firstOrNull()?.jsonObject
                val parts = first?.get("content")?.jsonObject?.get("parts")?.jsonArray
                val text = parts
                    ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.content }
                    ?.joinToString("\n")
                    ?.trim()
                    .orEmpty()

                val sources = extractGroundingSources(first)
                if (text.isBlank()) {
                    AiCompletionResult(
                        text = "",
                        errorCode = AiErrorCode.PROVIDER_UNAVAILABLE,
                        errorMessageBn = "এই AI Provider বর্তমানে কাজ করছে না।"
                    )
                } else {
                    AiCompletionResult(text = text, sources = sources)
                }
            }
        } catch (_: IOException) {
            AiCompletionResult(
                text = "",
                errorCode = AiErrorCode.NO_INTERNET,
                errorMessageBn = "ইন্টারনেট সংযোগ পাওয়া যাচ্ছে না।"
            )
        } catch (_: Exception) {
            AiCompletionResult(
                text = "",
                errorCode = AiErrorCode.PROVIDER_UNAVAILABLE,
                errorMessageBn = "এই AI Provider বর্তমানে কাজ করছে না।"
            )
        }
    }

    override suspend fun testConnection(apiKey: String, modelId: String): ConnectionTestResult {
        val result = generateReply(
            apiKey = apiKey,
            modelId = modelId,
            systemInstruction = "Reply with only one short word: OK",
            history = emptyList(),
            userPrompt = "Ping",
            enableWebGrounding = false
        )
        return if (result.errorCode == null && result.text.isNotBlank()) {
            ConnectionTestResult(true, "Gemini সংযোগ সফল হয়েছে ($modelId)।")
        } else {
            ConnectionTestResult(false, result.errorMessageBn ?: "Gemini সংযোগ ব্যর্থ হয়েছে।")
        }
    }

    private fun extractGroundingSources(candidate: JsonObject?): List<SourceReference> {
        val metadata = candidate?.get("groundingMetadata")?.jsonObject ?: return emptyList()
        val chunks = metadata["groundingChunks"]?.jsonArray ?: return emptyList()
        return chunks.mapNotNull { chunk ->
            val web = chunk.jsonObject["web"]?.jsonObject ?: return@mapNotNull null
            val uri = web["uri"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val title = web["title"]?.jsonPrimitive?.content ?: uri
            SourceReference(title = title, url = uri)
        }.distinctBy { it.url }
    }

    private fun mapHttpError(code: Int, rawBody: String): AiCompletionResult {
        val lower = rawBody.lowercase()
        return when {
            code == 400 && (lower.contains("api_key_invalid") || lower.contains("api key not valid")) ->
                AiCompletionResult("", errorCode = AiErrorCode.INVALID_KEY, errorMessageBn = "API Key সঠিক নয়।")
            code == 401 || code == 403 ->
                AiCompletionResult("", errorCode = AiErrorCode.INVALID_KEY, errorMessageBn = "API Key সঠিক নয়।")
            code == 429 || lower.contains("resource_exhausted") || lower.contains("quota") ->
                AiCompletionResult("", errorCode = AiErrorCode.QUOTA_EXCEEDED, errorMessageBn = "Gemini-এর Free Tier সীমা শেষ হয়েছে।")
            else ->
                AiCompletionResult("", errorCode = AiErrorCode.PROVIDER_UNAVAILABLE, errorMessageBn = "এই AI Provider বর্তমানে কাজ করছে না। (HTTP $code)")
        }
    }
}
