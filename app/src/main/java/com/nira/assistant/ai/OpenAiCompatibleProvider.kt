package com.nira.assistant.ai

import com.nira.assistant.data.model.AiProviderType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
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

class OpenAiCompatibleProvider(
    override val type: AiProviderType,
    private val endpointUrl: String,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()
) : AiProviderClient {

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
        val messages = buildJsonArray {
            add(buildJsonObject {
                put("role", JsonPrimitive("system"))
                put("content", JsonPrimitive(systemInstruction))
            })
            history.forEach { turn ->
                add(buildJsonObject {
                    put("role", JsonPrimitive(if (turn.isUser) "user" else "assistant"))
                    put("content", JsonPrimitive(turn.text))
                })
            }
            add(buildJsonObject {
                put("role", JsonPrimitive("user"))
                put("content", JsonPrimitive(userPrompt))
            })
        }

        val payload = buildJsonObject {
            put("model", JsonPrimitive(cleanModel))
            put("messages", messages)
        }

        val request = Request.Builder()
            .url(endpointUrl)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(mediaType))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext mapHttpError(response.code)
                }

                val root = json.parseToJsonElement(rawBody).jsonObject
                val content = root["choices"]?.jsonArray
                    ?.firstOrNull()?.jsonObject
                    ?.get("message")?.jsonObject
                    ?.get("content")?.jsonPrimitive?.content
                    ?.trim()
                    .orEmpty()

                if (content.isBlank()) {
                    AiCompletionResult(
                        text = "",
                        errorCode = AiErrorCode.PROVIDER_UNAVAILABLE,
                        errorMessageBn = "এই AI Provider বর্তমানে কাজ করছে না।"
                    )
                } else {
                    AiCompletionResult(text = content)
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
            systemInstruction = "Reply with only one word: OK",
            history = emptyList(),
            userPrompt = "Ping"
        )
        return if (result.errorCode == null && result.text.isNotBlank()) {
            ConnectionTestResult(true, "${type.displayName} সংযোগ সফল হয়েছে ($modelId)।")
        } else {
            ConnectionTestResult(false, result.errorMessageBn ?: "${type.displayName} সংযোগ ব্যর্থ হয়েছে।")
        }
    }

    private fun mapHttpError(code: Int): AiCompletionResult {
        return when (code) {
            401, 403 -> AiCompletionResult(
                text = "",
                errorCode = AiErrorCode.INVALID_KEY,
                errorMessageBn = "API Key সঠিক নয়।"
            )
            429 -> AiCompletionResult(
                text = "",
                errorCode = AiErrorCode.QUOTA_EXCEEDED,
                errorMessageBn = "${type.displayName}-এর ব্যবহার সীমা শেষ হয়েছে।"
            )
            else -> AiCompletionResult(
                text = "",
                errorCode = AiErrorCode.PROVIDER_UNAVAILABLE,
                errorMessageBn = "এই AI Provider বর্তমানে কাজ করছে না। (HTTP $code)"
            )
        }
    }
}
