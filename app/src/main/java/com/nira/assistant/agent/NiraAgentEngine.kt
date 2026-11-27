package com.nira.assistant.agent

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.nira.assistant.ai.AiChatTurn
import com.nira.assistant.ai.AiErrorCode
import com.nira.assistant.ai.ProviderRouter
import com.nira.assistant.browser.DefaultBrowserLauncher
import com.nira.assistant.browser.NiraAccessibilityService
import com.nira.assistant.data.model.AgentStatus
import com.nira.assistant.data.model.AiProviderType
import com.nira.assistant.data.model.MemoryCategory
import com.nira.assistant.data.model.SourceReference
import com.nira.assistant.data.repository.MemoryRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class AgentPlan(
    val intent: String = "DIRECT_ANSWER",
    val needsWebResearch: Boolean = false,
    val searchQuery: String = "",
    val openInDefaultBrowser: Boolean = false,
    val readActiveBrowserPage: Boolean = false,
    val memoryToSave: String = "",
    val memoryCategory: String = "FACT"
)

data class AgentReply(
    val text: String,
    val sources: List<SourceReference> = emptyList(),
    val actionNote: String? = null
)

class NiraAgentEngine(
    private val context: Context,
    private val router: ProviderRouter,
    private val memoryRepository: MemoryRepository
) {
    private val json = Json { ignoreUnknownKeys = true }

    private val _status = MutableStateFlow(AgentStatus.IDLE)
    val status: StateFlow<AgentStatus> = _status.asStateFlow()

    fun updateStatus(newStatus: AgentStatus) {
        _status.value = newStatus
    }

    fun isOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    suspend fun handleUserRequest(
        conversationId: Long,
        userMessage: String,
        provider: AiProviderType
    ): AgentReply {
        _status.value = AgentStatus.THINKING

        // 1. Always retrieve relevant local memories first (works offline too)
        val relevantMemories = memoryRepository.retrieveRelevantMemories(userMessage, maxResults = 6)
        val recentHistory = memoryRepository.getRecentMessages(conversationId, limit = 8)
            .map { AiChatTurn(isUser = it.isUser, text = it.text) }

        if (!isOnline()) {
            _status.value = AgentStatus.IDLE
            return handleOfflineQuery(userMessage, relevantMemories.map { it.content })
        }

        // 2. Ask the AI planner autonomously what tools/actions are needed (not keyword matching)
        val memoryContext = if (relevantMemories.isEmpty()) {
            "কোনো পূর্বের মেমোরি নেই।"
        } else {
            relevantMemories.joinToString("\n") { "- [${it.category.labelBn}] ${it.content}" }
        }

        val accessibilityActive = NiraAccessibilityService.isEnabledInSettings(context)
        val latestBrowserObs = NiraAccessibilityService.latestObservation.value

        val plannerPrompt = """
            You are NIRA's autonomous goal planner. Decide what actions are needed for the user's message.
            Respond ONLY with valid JSON matching this schema:
            {
              "intent": "WEB_RESEARCH | READ_BROWSER | DIRECT_ANSWER",
              "needsWebResearch": true/false,
              "searchQuery": "clean search query if web research is needed",
              "openInDefaultBrowser": true/false,
              "readActiveBrowserPage": true/false,
              "memoryToSave": "short durable fact/preference/project if the user shared something worth remembering long-term, else empty",
              "memoryCategory": "PREFERENCE | FACT | PROJECT"
            }
            Rules:
            - If the user asks for today's news, latest updates, live prices, weather, or current facts, set needsWebResearch=true.
            - Set openInDefaultBrowser=true ONLY if the user wants the browser opened or wants NIRA to research via the device browser.
            - Set readActiveBrowserPage=true if the user asks about what is currently open on screen or wants a webpage read.
            - Do NOT save casual greetings or questions as memoryToSave.
            
            Relevant local memories:
            $memoryContext
            
            Accessibility service enabled: $accessibilityActive
            User message: $userMessage
        """.trimIndent()

        val planRaw = router.ask(
            preferredProvider = provider,
            systemInstruction = "Output strict JSON only without markdown fences.",
            history = recentHistory.takeLast(4),
            userPrompt = plannerPrompt,
            enableWebGrounding = false
        )

        if (planRaw.errorCode != null) {
            _status.value = AgentStatus.IDLE
            return AgentReply(text = planRaw.errorMessageBn ?: "এই AI Provider বর্তমানে কাজ করছে না।")
        }

        val plan = parsePlan(planRaw.text)

        // Save durable memory if planner identified one
        if (plan.memoryToSave.isNotBlank()) {
            val cat = runCatching { MemoryCategory.valueOf(plan.memoryCategory) }
                .getOrDefault(MemoryCategory.FACT)
            memoryRepository.saveMemory(
                category = cat,
                content = plan.memoryToSave,
                keywords = userMessage.take(60),
                importance = 3
            )
        }

        var browserNote: String? = null
        var browserSnippet = ""

        // 3. Execute permitted browser actions when planned
        if (plan.openInDefaultBrowser && plan.searchQuery.isNotBlank()) {
            _status.value = AgentStatus.SEARCHING_WEB
            val launchedUrl = DefaultBrowserLauncher.searchInDefaultBrowser(context, plan.searchQuery)
            if (launchedUrl != null) {
                browserNote = "ডিফল্ট ব্রাউজারে অনুসন্ধান খোলা হয়েছে: ${plan.searchQuery}"
                if (accessibilityActive) {
                    _status.value = AgentStatus.READING_PAGE
                    delay(1800)
                    val obs = NiraAccessibilityService.activeInstance()?.captureCurrentPage()
                    if (obs != null) {
                        if (obs.blockedReason != null) {
                            browserNote += "\n${obs.blockedReason}"
                        } else if (obs.extractedText.isNotBlank()) {
                            browserSnippet = "\n[ব্রাউজারে দৃশ্যমান তথ্য (${obs.urlOrDomain})]:\n${obs.extractedText.take(1800)}"
                        }
                    }
                }
            }
        } else if (plan.readActiveBrowserPage) {
            _status.value = AgentStatus.READING_PAGE
            if (!accessibilityActive) {
                browserNote = "ওয়েবপেজের লেখা পড়ার জন্য Accessibility অনুমতি চালু করা নেই। Permissions Guide থেকে চালু করতে পারেন।"
            } else {
                val obs = NiraAccessibilityService.activeInstance()?.captureCurrentPage() ?: latestBrowserObs
                if (obs == null) {
                    browserNote = "ওয়েবসাইটের তথ্য পড়া যাচ্ছে না।"
                } else if (obs.blockedReason != null) {
                    browserNote = obs.blockedReason
                } else {
                    browserSnippet = "\n[সক্রিয় ওয়েবপেজ (${obs.pageTitle})]:\n${obs.extractedText.take(2200)}"
                    browserNote = "সক্রিয় ওয়েবপেজ থেকে দৃশ্যমান লেখা পড়া হয়েছে।"
                }
            }
        }

        // 4. Synthesize final natural Bengali response
        if (plan.needsWebResearch) {
            _status.value = AgentStatus.COMPARING_SOURCES
        } else {
            _status.value = AgentStatus.PREPARING_ANSWER
        }

        val assistantSystemPrompt = """
            তুমি NIRA (নীরা) — ব্যবহারকারীর স্নেহশীল, বুদ্ধিমান ও নির্ভরযোগ্য ব্যক্তিগত AI সহকারী।
            নির্দেশনা:
            - ব্যবহারকারী যে ভাষায় কথা বলছেন (প্রধানত স্বাভাবিক সাবলীল বাংলা, প্রয়োজনে ইংরেজি), সেই ভাষায় আন্তরিক ও পরিষ্কারভাবে উত্তর দাও।
            - কথোপকথনের পূর্বের প্রসঙ্গ ও স্থানীয় মেমোরি মাথায় রাখো; জানা তথ্য আবার জিজ্ঞেস করো না।
            - কখনোই কোনো ভুয়া ব্রাউজার কার্যক্রম, লিংক বা ফলাফল বানিয়ে বলবে না। কেবল বাস্তব পর্যবেক্ষণ ও যাচাইকৃত উৎস উল্লেখ করো।
            - সংবাদ বা সাম্প্রতিক তথ্য হলে শিরোনাম, সংবাদমাধ্যমের নাম, তারিখ (জানা থাকলে) এবং মূল সারসংক্ষেপ গুছিয়ে বলো।
            
            ব্যবহারকারীর প্রাসঙ্গিক স্থানীয় মেমোরি:
            $memoryContext
        """.trimIndent()

        val finalPrompt = buildString {
            append(userMessage)
            if (browserSnippet.isNotBlank()) {
                append("\n\n").append(browserSnippet)
            }
        }

        val answerResult = router.ask(
            preferredProvider = provider,
            systemInstruction = assistantSystemPrompt,
            history = recentHistory,
            userPrompt = finalPrompt,
            enableWebGrounding = plan.needsWebResearch
        )

        _status.value = AgentStatus.IDLE

        if (answerResult.errorCode != null) {
            return AgentReply(
                text = answerResult.errorMessageBn ?: "এই AI Provider বর্তমানে কাজ করছে না।",
                actionNote = browserNote
            )
        }

        return AgentReply(
            text = answerResult.text,
            sources = answerResult.sources,
            actionNote = browserNote
        )
    }

    private fun handleOfflineQuery(query: String, relevantMemories: List<String>): AgentReply {
        return if (relevantMemories.isNotEmpty()) {
            val joined = relevantMemories.joinToString("\n• ", prefix = "• ")
            AgentReply(
                text = "ইন্টারনেট সংযোগ পাওয়া যাচ্ছে না। তবে আপনার ফোনে সংরক্ষিত প্রাসঙ্গিক তথ্য পাওয়া গেছে:\n\n$joined\n\nলাইভ AI উত্তর ও ওয়েব অনুসন্ধানের জন্য ইন্টারনেট সংযোগ চালু করুন।"
            )
        } else {
            AgentReply(
                text = "ইন্টারনেট সংযোগ পাওয়া যাচ্ছে না। লাইভ AI উত্তর এবং ওয়েব অনুসন্ধানের জন্য ইন্টারনেট প্রয়োজন; তবে আপনি Memory ও History স্ক্রিন থেকে সংরক্ষিত সব তথ্য অফলাইনেই দেখতে পারবেন।"
            )
        }
    }

    private fun parsePlan(raw: String): AgentPlan {
        val cleaned = raw
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start == -1 || end <= start) return AgentPlan()
        return runCatching {
            json.decodeFromString<AgentPlan>(cleaned.substring(start, end + 1))
        }.getOrDefault(AgentPlan())
    }
}
