package com.nira.assistant.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nira.assistant.NiraApplication
import com.nira.assistant.ai.ConnectionTestResult
import com.nira.assistant.browser.DefaultBrowserLauncher
import com.nira.assistant.browser.NiraAccessibilityService
import com.nira.assistant.data.local.NiraSettings
import com.nira.assistant.data.model.AgentStatus
import com.nira.assistant.data.model.AiProviderType
import com.nira.assistant.data.model.ChatMessage
import com.nira.assistant.data.model.ConversationSummary
import com.nira.assistant.data.model.MemoryCategory
import com.nira.assistant.data.model.MemoryItem
import com.nira.assistant.data.model.PendingConfirmation
import com.nira.assistant.data.model.ProviderStatus
import com.nira.assistant.voice.NiraVoiceService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NiraViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as NiraApplication
    private val vault = app.vault
    private val prefs = app.preferences
    private val memoryRepo = app.memoryRepository
    private val router = app.providerRouter
    private val agent = app.agentEngine
    val speechManager = app.speechManager

    val settings: StateFlow<NiraSettings> = prefs.settingsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        NiraSettings()
    )

    val conversations: StateFlow<List<ConversationSummary>> = memoryRepo.observeConversations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memories: StateFlow<List<MemoryItem>> = memoryRepo.observeMemories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeConversationId = MutableStateFlow(-1L)
    val activeConversationId: StateFlow<Long> = _activeConversationId.asStateFlow()

    @Suppress("OPT_IN_USAGE")
    val messages: StateFlow<List<ChatMessage>> = _activeConversationId
        .flatMapLatest { id ->
            if (id <= 0L) flowOf(emptyList()) else memoryRepo.observeMessages(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _agentStatus = MutableStateFlow(AgentStatus.IDLE)
    val agentStatus: StateFlow<AgentStatus> = _agentStatus.asStateFlow()

    private val _providerStatuses = MutableStateFlow<List<ProviderStatus>>(emptyList())
    val providerStatuses: StateFlow<List<ProviderStatus>> = _providerStatuses.asStateFlow()

    private val _testResults = MutableStateFlow<Map<AiProviderType, ConnectionTestResult>>(emptyMap())
    val testResults: StateFlow<Map<AiProviderType, ConnectionTestResult>> = _testResults.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    init {
        refreshProviders()
        viewModelScope.launch {
            agent.status.collect { st -> _agentStatus.value = st }
        }
        viewModelScope.launch {
            speechManager.isListening.collect { listening ->
                if (listening) {
                    _agentStatus.value = AgentStatus.LISTENING
                } else if (_agentStatus.value == AgentStatus.LISTENING) {
                    _agentStatus.value = AgentStatus.IDLE
                }
            }
        }
        viewModelScope.launch {
            speechManager.isSpeaking.collect { speaking ->
                if (speaking) {
                    _agentStatus.value = AgentStatus.SPEAKING
                } else if (_agentStatus.value == AgentStatus.SPEAKING) {
                    _agentStatus.value = AgentStatus.IDLE
                }
            }
        }
        viewModelScope.launch {
            prefs.settingsFlow.collect { current ->
                if (_activeConversationId.value <= 0L) {
                    if (current.activeConversationId > 0L) {
                        _activeConversationId.value = current.activeConversationId
                    } else {
                        val existing = conversations.value.firstOrNull()?.id
                        if (existing != null) {
                            _activeConversationId.value = existing
                        }
                    }
                }
            }
        }
    }

    fun refreshProviders() {
        _providerStatuses.value = AiProviderType.entries.map { type ->
            val test = _testResults.value[type]
            ProviderStatus(
                type = type,
                hasKey = vault.hasApiKey(type),
                modelId = vault.getModelId(type),
                enabled = router.isProviderEnabled(type),
                lastTestMessage = test?.messageBn,
                lastTestSuccess = test?.success
            )
        }
    }

    fun getSavedKey(type: AiProviderType): String = vault.getApiKey(type).orEmpty()

    fun saveProviderConfig(type: AiProviderType, apiKey: String, modelId: String) {
        vault.saveApiKey(type, apiKey)
        vault.saveModelId(type, modelId)
        refreshProviders()
        _bannerMessage.value = "${type.displayName} কনফিগারেশন সংরক্ষিত হয়েছে।"
    }

    fun removeProviderKey(type: AiProviderType) {
        vault.removeApiKey(type)
        refreshProviders()
        _bannerMessage.value = "${type.displayName} API Key মুছে ফেলা হয়েছে।"
    }

    fun setOpenAiEnabled(enabled: Boolean) {
        vault.setOpenAiEnabled(enabled)
        if (!enabled && settings.value.activeProvider == AiProviderType.OPENAI) {
            setDefaultProvider(AiProviderType.GEMINI)
        }
        refreshProviders()
    }

    fun setDefaultProvider(type: AiProviderType) {
        if (type == AiProviderType.OPENAI && !vault.isOpenAiEnabled()) {
            _bannerMessage.value = "আগে OpenAI ব্যবহারের অনুমোদন সুইচ চালু করুন।"
            return
        }
        viewModelScope.launch {
            prefs.setActiveProvider(type)
            refreshProviders()
        }
    }

    fun testProviderConnection(type: AiProviderType, candidateKey: String, modelId: String) {
        viewModelScope.launch {
            val res = router.testProvider(type, candidateKey, modelId)
            _testResults.value = _testResults.value + (type to res)
            refreshProviders()
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch { prefs.setOnboardingCompleted(true) }
    }

    fun startNewConversation() {
        viewModelScope.launch {
            val id = memoryRepo.createConversation()
            _activeConversationId.value = id
            prefs.setActiveConversationId(id)
        }
    }

    fun selectConversation(conversationId: Long) {
        _activeConversationId.value = conversationId
        viewModelScope.launch { prefs.setActiveConversationId(conversationId) }
    }

    fun sendUserMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty()) return

        viewModelScope.launch {
            var convId = _activeConversationId.value
            if (convId <= 0L) {
                convId = memoryRepo.createConversation(text.take(42))
                _activeConversationId.value = convId
                prefs.setActiveConversationId(convId)
            }

            memoryRepo.saveMessage(convId, isUser = true, text = text)
            val reply = agent.handleUserRequest(
                conversationId = convId,
                userMessage = text,
                provider = settings.value.activeProvider
            )
            memoryRepo.saveMessage(
                conversationId = convId,
                isUser = false,
                text = reply.text,
                sources = reply.sources,
                actionNote = reply.actionNote
            )

            val cfg = settings.value
            if (cfg.autoSpeakReplies) {
                speechManager.speak(
                    text = reply.text,
                    rate = cfg.speechRate,
                    pitch = cfg.speechPitch,
                    preferredVoiceName = cfg.preferredVoiceName,
                    onDone = {
                        if (cfg.continuousVoiceSession) {
                            speechManager.startListening(cfg.preferredLanguage) { nextUtterance ->
                                sendUserMessage(nextUtterance)
                            }
                        }
                    }
                )
            }
        }
    }

    fun startVoiceListening() {
        val cfg = settings.value
        if (cfg.continuousVoiceSession) {
            NiraVoiceService.start(app)
        }
        speechManager.startListening(cfg.preferredLanguage) { transcript ->
            sendUserMessage(transcript)
        }
    }

    fun stopVoiceSession() {
        speechManager.stopListening()
        speechManager.stopSpeaking()
        NiraVoiceService.stop(app)
        _agentStatus.value = AgentStatus.IDLE
    }

    fun openExternalUrl(url: String) {
        DefaultBrowserLauncher.openUrl(app, url)
    }

    fun openAccessibilitySettings() {
        NiraAccessibilityService.openAccessibilitySettings(app)
    }

    fun isAccessibilityEnabled(): Boolean = NiraAccessibilityService.isEnabledInSettings(app)

    fun addOrUpdateMemory(item: MemoryItem) {
        viewModelScope.launch {
            if (item.id == 0L) {
                memoryRepo.saveMemory(item.category, item.content, item.keywords, item.importance)
            } else {
                memoryRepo.updateMemory(item)
            }
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch { memoryRepo.deleteMemory(id) }
    }

    fun deleteConversation(id: Long) {
        viewModelScope.launch {
            memoryRepo.deleteConversation(id)
            if (_activeConversationId.value == id) {
                _activeConversationId.value = -1L
            }
        }
    }

    fun requestClearHistoryConfirmation() {
        _pendingConfirmation.value = PendingConfirmation(
            id = "clear_history",
            titleBn = "সব কথোপকথন মুছে ফেলবেন?",
            descriptionBn = "আপনার ফোনে সংরক্ষিত সব কথোপকথনের ইতিহাস স্থায়ীভাবে মুছে যাবে।",
            confirmLabelBn = "হ্যাঁ, মুছে ফেলুন",
            actionType = "CLEAR_HISTORY",
            payload = emptyMap()
        )
    }

    fun requestClearAllMemoryConfirmation() {
        _pendingConfirmation.value = PendingConfirmation(
            id = "clear_all",
            titleBn = "সব স্থানীয় মেমোরি মুছে ফেলবেন?",
            descriptionBn = "সংরক্ষিত মেমোরি ও কথোপকথনের ইতিহাস সম্পূর্ণভাবে মুছে যাবে।",
            confirmLabelBn = "সব মুছে ফেলুন",
            actionType = "CLEAR_ALL",
            payload = emptyMap()
        )
    }

    fun confirmPendingAction() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        viewModelScope.launch {
            when (pending.actionType) {
                "CLEAR_HISTORY" -> {
                    memoryRepo.clearConversationHistory()
                    _activeConversationId.value = -1L
                    _bannerMessage.value = "সব কথোপকথন মুছে ফেলা হয়েছে।"
                }
                "CLEAR_ALL" -> {
                    memoryRepo.clearAllLocalData()
                    _activeConversationId.value = -1L
                    _bannerMessage.value = "সব স্থানীয় মেমোরি ও ইতিহাস মুছে ফেলা হয়েছে।"
                }
            }
        }
    }

    fun dismissConfirmation() {
        _pendingConfirmation.value = null
    }

    fun exportLocalData(onReady: (String) -> Unit) {
        viewModelScope.launch {
            val raw = memoryRepo.exportToJson()
            onReady(raw)
        }
    }

    fun importLocalData(rawJson: String) {
        viewModelScope.launch {
            runCatching {
                val count = memoryRepo.importFromJson(rawJson)
                _bannerMessage.value = "$count টি মেমোরি ও কথোপকথন সফলভাবে আমদানি করা হয়েছে।"
            }.onFailure {
                _bannerMessage.value = "ফাইলটি সঠিক NIRA ব্যাকআপ ফরম্যাটে নেই।"
            }
        }
    }

    fun updateSpeechRate(rate: Float) {
        viewModelScope.launch { prefs.setSpeechRate(rate) }
    }

    fun updateSpeechPitch(pitch: Float) {
        viewModelScope.launch { prefs.setSpeechPitch(pitch) }
    }

    fun updatePreferredVoice(name: String) {
        viewModelScope.launch { prefs.setPreferredVoiceName(name) }
    }

    fun updateAutoSpeak(enabled: Boolean) {
        viewModelScope.launch { prefs.setAutoSpeakReplies(enabled) }
    }

    fun updateContinuousVoice(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setContinuousVoiceSession(enabled)
            if (!enabled) NiraVoiceService.stop(app)
        }
    }

    fun updatePreferredLanguage(lang: String) {
        viewModelScope.launch { prefs.setPreferredLanguage(lang) }
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    override fun onCleared() {
        super.onCleared()
        speechManager.release()
    }
}
