package com.nira.assistant

import android.app.Application
import com.nira.assistant.agent.NiraAgentEngine
import com.nira.assistant.ai.ProviderRouter
import com.nira.assistant.data.local.NiraDatabase
import com.nira.assistant.data.local.PreferencesStore
import com.nira.assistant.data.repository.MemoryRepository
import com.nira.assistant.data.security.KeystoreVault
import com.nira.assistant.voice.NiraSpeechManager

/**
 * Lightweight manual dependency container optimized for low-memory Android 12 devices (4 GB RAM).
 */
class NiraApplication : Application() {
    val vault by lazy { KeystoreVault(this) }
    val preferences by lazy { PreferencesStore(this) }
    val database by lazy { NiraDatabase.getInstance(this) }
    val memoryRepository by lazy { MemoryRepository(database.dao()) }
    val providerRouter by lazy { ProviderRouter(vault) }
    val agentEngine by lazy { NiraAgentEngine(this, providerRouter, memoryRepository) }
    val speechManager by lazy { NiraSpeechManager(this) }
}
