package com.nira.assistant.data.model

import kotlinx.serialization.Serializable

enum class AiProviderType(
    val displayName: String,
    val bengaliName: String,
    val defaultModel: String,
    val isPotentiallyPaidByDefault: Boolean
) {
    GEMINI(
        displayName = "Google Gemini",
        bengaliName = "গুগল জেমিনি (ডিফল্ট)",
        defaultModel = "gemini-2.5-flash",
        isPotentiallyPaidByDefault = false
    ),
    GROQ(
        displayName = "Groq",
        bengaliName = "গ্রক (বিকল্প ফ্রি টিয়ার)",
        defaultModel = "llama-3.3-70b-versatile",
        isPotentiallyPaidByDefault = false
    ),
    OPENAI(
        displayName = "OpenAI",
        bengaliName = "ওপেনএআই (ঐচ্ছিক ও ব্যয়সাপেক্ষ)",
        defaultModel = "gpt-4o-mini",
        isPotentiallyPaidByDefault = true
    )
}

enum class AgentStatus(val labelBn: String, val labelEn: String) {
    IDLE("প্রস্তুত", "Ready"),
    LISTENING("শুনছি...", "Listening..."),
    THINKING("ভাবছি...", "Thinking..."),
    SEARCHING_WEB("ওয়েবে খুঁজছি...", "Searching the web..."),
    READING_PAGE("ওয়েবপেজ পড়ছি...", "Reading webpage..."),
    COMPARING_SOURCES("তথ্য যাচাই করছি...", "Comparing sources..."),
    CHECKING_CALENDAR("ক্যালেন্ডার দেখছি...", "Checking calendar..."),
    PREPARING_ANSWER("উত্তর সাজাচ্ছি...", "Preparing your answer..."),
    SPEAKING("বলছি...", "Speaking...")
}

enum class MemoryCategory(val labelBn: String) {
    PREFERENCE("পছন্দ ও অভ্যাস"),
    FACT("ব্যক্তিগত তথ্য"),
    PROJECT("চলমান কাজ ও সিদ্ধান্ত"),
    TEMPORARY("সাময়িক প্রসঙ্গ")
}

@Serializable
data class SourceReference(
    val title: String,
    val url: String,
    val publishedDate: String = "",
    val snippet: String = "",
    val imageUrl: String = ""
)

data class ChatMessage(
    val id: Long = 0L,
    val conversationId: Long,
    val isUser: Boolean,
    val text: String,
    val sources: List<SourceReference> = emptyList(),
    val actionNote: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class ConversationSummary(
    val id: Long,
    val title: String,
    val updatedAt: Long
)

data class MemoryItem(
    val id: Long = 0L,
    val category: MemoryCategory,
    val content: String,
    val keywords: String,
    val importance: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class ProviderStatus(
    val type: AiProviderType,
    val hasKey: Boolean,
    val modelId: String,
    val enabled: Boolean,
    val lastTestMessage: String? = null,
    val lastTestSuccess: Boolean? = null
)

data class BrowserObservation(
    val packageName: String,
    val pageTitle: String,
    val urlOrDomain: String,
    val headings: List<String>,
    val extractedText: String,
    val blockedReason: String? = null,
    val observedAt: Long = System.currentTimeMillis()
)

data class PendingConfirmation(
    val id: String,
    val titleBn: String,
    val descriptionBn: String,
    val confirmLabelBn: String,
    val actionType: String,
    val payload: Map<String, String>
)

@Serializable
data class ExportBundle(
    val exportedAt: Long,
    val app: String = "NIRA",
    val memories: List<ExportMemory>,
    val conversations: List<ExportConversation>
)

@Serializable
data class ExportMemory(
    val category: String,
    val content: String,
    val keywords: String,
    val importance: Int,
    val createdAt: Long
)

@Serializable
data class ExportConversation(
    val title: String,
    val updatedAt: Long,
    val messages: List<ExportMessage>
)

@Serializable
data class ExportMessage(
    val isUser: Boolean,
    val text: String,
    val createdAt: Long
)
