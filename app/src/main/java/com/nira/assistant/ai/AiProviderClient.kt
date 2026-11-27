package com.nira.assistant.ai

import com.nira.assistant.data.model.AiProviderType
import com.nira.assistant.data.model.SourceReference

data class AiChatTurn(
    val isUser: Boolean,
    val text: String
)

data class AiCompletionResult(
    val text: String,
    val sources: List<SourceReference> = emptyList(),
    val errorCode: AiErrorCode? = null,
    val errorMessageBn: String? = null
)

enum class AiErrorCode {
    NO_INTERNET,
    MISSING_KEY,
    INVALID_KEY,
    QUOTA_EXCEEDED,
    PROVIDER_DISABLED,
    PROVIDER_UNAVAILABLE
}

data class ConnectionTestResult(
    val success: Boolean,
    val messageBn: String
)

interface AiProviderClient {
    val type: AiProviderType

    suspend fun generateReply(
        apiKey: String,
        modelId: String,
        systemInstruction: String,
        history: List<AiChatTurn>,
        userPrompt: String,
        enableWebGrounding: Boolean = false
    ): AiCompletionResult

    suspend fun testConnection(apiKey: String, modelId: String): ConnectionTestResult
}
