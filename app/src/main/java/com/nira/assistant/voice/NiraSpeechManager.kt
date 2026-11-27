package com.nira.assistant.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class AvailableVoiceInfo(
    val name: String,
    val localeTag: String,
    val isFemaleHint: Boolean
)

class NiraSpeechManager(private val context: Context) {

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<AvailableVoiceInfo>>(emptyList())
    val availableVoices: StateFlow<List<AvailableVoiceInfo>> = _availableVoices.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    private var onFinalTranscript: ((String) -> Unit)? = null
    private var onSpeechFinished: (() -> Unit)? = null

    init {
        initTts()
    }

    private fun initTts() {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                val bnLocale = Locale("bn", "BD")
                val res = tts?.setLanguage(bnLocale)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.setLanguage(Locale("bn", "IN"))
                }
                refreshVoices()
                selectBestFemaleVoice("")
            }
        }
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _isSpeaking.value = true
            }

            override fun onDone(utteranceId: String?) {
                _isSpeaking.value = false
                onSpeechFinished?.invoke()
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _isSpeaking.value = false
            }
        })
    }

    fun refreshVoices() {
        val engine = tts ?: return
        val voices = runCatching { engine.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        _availableVoices.value = voices
            .filter { it.locale.language == "bn" || it.locale.language == "en" }
            .sortedWith(compareBy<Voice> { it.locale.language != "bn" }.thenBy { it.name })
            .map { voice ->
                val lower = voice.name.lowercase()
                val femaleHint = lower.contains("female") ||
                    lower.contains("bn-bd-x-ban") ||
                    lower.contains("bn-in-x-bnf") ||
                    lower.contains("sfg") ||
                    lower.contains("iol") ||
                    lower.contains("wavenet-a") ||
                    lower.contains("wavenet-c")
                AvailableVoiceInfo(
                    name = voice.name,
                    localeTag = voice.locale.toLanguageTag(),
                    isFemaleHint = femaleHint
                )
            }
    }

    fun selectBestFemaleVoice(preferredVoiceName: String) {
        val engine = tts ?: return
        val voices = runCatching { engine.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        if (voices.isEmpty()) return

        val chosen = if (preferredVoiceName.isNotBlank()) {
            voices.firstOrNull { it.name == preferredVoiceName }
        } else {
            voices.firstOrNull {
                it.locale.language == "bn" && (
                    it.name.lowercase().contains("female") ||
                        it.name.lowercase().contains("ban") ||
                        it.name.lowercase().contains("bnf")
                    )
            } ?: voices.firstOrNull { it.locale.language == "bn" }
        }
        if (chosen != null) {
            engine.voice = chosen
        }
    }

    fun speak(
        text: String,
        rate: Float = 0.95f,
        pitch: Float = 1.05f,
        preferredVoiceName: String = "",
        onDone: (() -> Unit)? = null
    ) {
        val clean = text.trim()
        if (!ttsReady || clean.isEmpty()) {
            onDone?.invoke()
            return
        }
        onSpeechFinished = onDone
        selectBestFemaleVoice(preferredVoiceName)
        tts?.setSpeechRate(rate.coerceIn(0.6f, 1.6f))
        tts?.setPitch(pitch.coerceIn(0.7f, 1.4f))
        tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "nira_utterance_${System.currentTimeMillis()}")
    }

    fun stopSpeaking() {
        tts?.stop()
        _isSpeaking.value = false
    }

    fun startListening(
        languageTag: String = "bn-BD",
        onResult: (String) -> Unit
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _voiceError.value = "এই ফোনে স্পিচ রিকগনিশন সেবা পাওয়া যাচ্ছে না।"
            return
        }

        stopSpeaking()
        _voiceError.value = null
        _partialTranscript.value = ""
        onFinalTranscript = onResult

        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    _isListening.value = false
                }

                override fun onError(error: Int) {
                    _isListening.value = false
                    _voiceError.value = when (error) {
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "মাইক্রোফোন Permission দেওয়া হয়নি।"
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "ভয়েস চেনার জন্য ইন্টারনেট সংযোগ প্রয়োজন।"
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "কোনো কথা স্পষ্ট শোনা যায়নি, আবার চেষ্টা করুন।"
                        else -> "ভয়েস ইনপুট নেওয়া যায়নি।"
                    }
                }

                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull()?.trim().orEmpty()
                    _partialTranscript.value = ""
                    if (best.isNotEmpty()) {
                        onFinalTranscript?.invoke(best)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull().orEmpty()
                    _partialTranscript.value = partial
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        speechRecognizer?.startListening(intent)
    }

    fun stopListening() {
        speechRecognizer?.stopListening()
        _isListening.value = false
    }

    fun clearError() {
        _voiceError.value = null
    }

    fun release() {
        speechRecognizer?.destroy()
        speechRecognizer = null
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
