package com.nira.assistant.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nira.assistant.data.model.AiProviderType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.niraDataStore by preferencesDataStore(name = "nira_preferences")

data class NiraSettings(
    val onboardingCompleted: Boolean = false,
    val activeProvider: AiProviderType = AiProviderType.GEMINI,
    val preferredLanguage: String = "bn-BD",
    val speechRate: Float = 0.95f,
    val speechPitch: Float = 1.05f,
    val preferredVoiceName: String = "",
    val autoSpeakReplies: Boolean = true,
    val continuousVoiceSession: Boolean = false,
    val activeConversationId: Long = -1L
)

class PreferencesStore(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val ACTIVE_PROVIDER = stringPreferencesKey("active_provider")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
        val PREFERRED_VOICE_NAME = stringPreferencesKey("preferred_voice_name")
        val AUTO_SPEAK_REPLIES = booleanPreferencesKey("auto_speak_replies")
        val CONTINUOUS_VOICE = booleanPreferencesKey("continuous_voice_session")
        val ACTIVE_CONVERSATION_ID = longPreferencesKey("active_conversation_id")
    }

    val settingsFlow: Flow<NiraSettings> = context.niraDataStore.data.map { prefs ->
        val providerName = prefs[Keys.ACTIVE_PROVIDER] ?: AiProviderType.GEMINI.name
        val provider = runCatching { AiProviderType.valueOf(providerName) }
            .getOrDefault(AiProviderType.GEMINI)

        NiraSettings(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            activeProvider = provider,
            preferredLanguage = prefs[Keys.PREFERRED_LANGUAGE] ?: "bn-BD",
            speechRate = prefs[Keys.SPEECH_RATE] ?: 0.95f,
            speechPitch = prefs[Keys.SPEECH_PITCH] ?: 1.05f,
            preferredVoiceName = prefs[Keys.PREFERRED_VOICE_NAME] ?: "",
            autoSpeakReplies = prefs[Keys.AUTO_SPEAK_REPLIES] ?: true,
            continuousVoiceSession = prefs[Keys.CONTINUOUS_VOICE] ?: false,
            activeConversationId = prefs[Keys.ACTIVE_CONVERSATION_ID] ?: -1L
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.niraDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setActiveProvider(provider: AiProviderType) {
        context.niraDataStore.edit { it[Keys.ACTIVE_PROVIDER] = provider.name }
    }

    suspend fun setPreferredLanguage(langTag: String) {
        context.niraDataStore.edit { it[Keys.PREFERRED_LANGUAGE] = langTag }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.niraDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.6f, 1.6f) }
    }

    suspend fun setSpeechPitch(pitch: Float) {
        context.niraDataStore.edit { it[Keys.SPEECH_PITCH] = pitch.coerceIn(0.7f, 1.4f) }
    }

    suspend fun setPreferredVoiceName(voiceName: String) {
        context.niraDataStore.edit { it[Keys.PREFERRED_VOICE_NAME] = voiceName }
    }

    suspend fun setAutoSpeakReplies(enabled: Boolean) {
        context.niraDataStore.edit { it[Keys.AUTO_SPEAK_REPLIES] = enabled }
    }

    suspend fun setContinuousVoiceSession(enabled: Boolean) {
        context.niraDataStore.edit { it[Keys.CONTINUOUS_VOICE] = enabled }
    }

    suspend fun setActiveConversationId(id: Long) {
        context.niraDataStore.edit { it[Keys.ACTIVE_CONVERSATION_ID] = id }
    }
}
