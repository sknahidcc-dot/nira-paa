package com.nira.assistant.ai

import com.nira.assistant.data.model.AiProviderType
import com.nira.assistant.data.security.KeystoreVault

/**
 * Routes AI requests strictly according to user preference and cost-safety policy:
 * - Never automatically switches to potentially paid OpenAI.
 * - OpenAI stays disabled until explicitly opted in by the user.
 */
class ProviderRouter(
    private val vault: KeystoreVault,
    private val gemini: AiProviderClient = GeminiProvider(),
    private val groq: AiProviderClient = OpenAiCompatibleProvider(
        type = AiProviderType.GROQ,
        endpointUrl = "https://api.groq.com/openai/v1/chat/completions"
    ),
    private val openAi: AiProviderClient = OpenAiCompatibleProvider(
        type = AiProviderType.OPENAI,
        endpointUrl = "https://api.openai.com/v1/chat/completions"
    )
) {

    fun clientFor(type: AiProviderType): AiProviderClient = when (type) {
        AiProviderType.GEMINI -> gemini
        AiProviderType.GROQ -> groq
        AiProviderType.OPENAI -> openAi
    }

    fun isProviderEnabled(type: AiProviderType): Boolean {
        return when (type) {
            AiProviderType.GEMINI, AiProviderType.GROQ -> true
            AiProviderType.OPENAI -> vault.isOpenAiEnabled()
        }
    }

    suspend fun ask(
        preferredProvider: AiProviderType,
        systemInstruction: String,
        history: List<AiChatTurn>,
        userPrompt: String,
        enableWebGrounding: Boolean = false
    ): AiCompletionResult {
        if (!isProviderEnabled(preferredProvider)) {
            return AiCompletionResult(
                text = "",
                errorCode = AiErrorCode.PROVIDER_DISABLED,
                errorMessageBn = "OpenAI বর্তমানে বন্ধ আছে। ব্যয়-সতর্কতা পড়ে Settings থেকে চালু করতে পারেন অথবা Gemini/Groq ব্যবহার করুন।"
            )
        }

        val apiKey = vault.getApiKey(preferredProvider)
        if (apiKey.isNullOrBlank()) {
            val fallbackHint = if (preferredProvider == AiProviderType.GEMINI && vault.hasApiKey(AiProviderType.GROQ)) {
                "Gemini-এর API Key সেট করা নেই। Settings থেকে Key যোগ করুন অথবা Groq নির্বাচন করুন।"
            } else {
                "${preferredProvider.displayName}-এর API Key সেট করা নেই। Settings থেকে Key যোগ করুন।"
            }
            return AiCompletionResult(
                text = "",
                errorCode = AiErrorCode.MISSING_KEY,
                errorMessageBn = fallbackHint
            )
        }

        val modelId = vault.getModelId(preferredProvider)
        val result = clientFor(preferredProvider).generateReply(
            apiKey = apiKey,
            modelId = modelId,
            systemInstruction = systemInstruction,
            history = history,
            userPrompt = userPrompt,
            enableWebGrounding = enableWebGrounding && preferredProvider == AiProviderType.GEMINI
        )

        if (result.errorCode == AiErrorCode.QUOTA_EXCEEDED && preferredProvider == AiProviderType.GEMINI) {
            val groqHint = if (vault.hasApiKey(AiProviderType.GROQ)) {
                " আপনি চাইলে Settings থেকে ফ্রি Groq প্রোভাইডারে সুইচ করতে পারেন, অথবা অফলাইন মেমোরি ব্যবহার করতে পারেন।"
            } else {
                " আপনি বিকল্প ফ্রি Groq Key যোগ করতে পারেন অথবা অফলাইনে সেভ করা তথ্য দেখতে পারেন।"
            }
            return result.copy(errorMessageBn = (result.errorMessageBn ?: "") + groqHint)
        }

        return result
    }

    suspend fun testProvider(type: AiProviderType, candidateKey: String, modelId: String): ConnectionTestResult {
        if (candidateKey.isBlank()) {
            return ConnectionTestResult(false, "অনুগ্রহ করে আগে API Key লিখুন।")
        }
        return clientFor(type).testConnection(candidateKey.trim(), modelId.trim().ifEmpty { type.defaultModel })
    }
}
