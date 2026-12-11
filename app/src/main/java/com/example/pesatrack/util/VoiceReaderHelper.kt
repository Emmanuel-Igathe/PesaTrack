package com.example.pesatrack.util

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Accessibility voice reader backed by Android's built-in TextToSpeech engine.
 * Supports English, Swahili, French, Afrikaans, Spanish, Italian, German, and Arabic.
 */
class VoiceReaderHelper(context: Context) : TextToSpeech.OnInitListener {

    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = TextToSpeech(appContext, this)

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _languageStatusWarning = MutableStateFlow<String?>(null)
    val languageStatusWarning: StateFlow<String?> = _languageStatusWarning.asStateFlow()

    private var pendingText: String? = null
    private var pendingLangCode: String = "en"
    private var pendingRate: Float = 1.0f

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _isSpeaking.value = true
                }

                override fun onDone(utteranceId: String?) {
                    _isSpeaking.value = false
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _isSpeaking.value = false
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    _isSpeaking.value = false
                }
            })
            _isReady.value = true
            val queued = pendingText
            if (queued != null) {
                pendingText = null
                speak(queued, pendingLangCode, pendingRate)
            }
        } else {
            Log.w(TAG, "TextToSpeech initialization failed with status=$status")
            _languageStatusWarning.value = "Text-to-Speech engine is unavailable on this device."
        }
    }

    fun speak(rawText: String, languageCode: String, speechRate: Float = 1.0f) {
        val cleaned = sanitizeForSpeech(rawText)
        if (cleaned.isBlank()) return

        if (!_isReady.value || tts == null) {
            pendingText = cleaned
            pendingLangCode = languageCode
            pendingRate = speechRate
            return
        }

        val engine = tts ?: return
        val lang = AppLanguages.getByCode(languageCode)
        val regionalLocale = Locale.forLanguageTag(lang.ttsLocaleTag)
        val baseLocale = Locale(lang.code)

        var langResult = engine.setLanguage(regionalLocale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            langResult = engine.setLanguage(baseLocale)
        }

        _languageStatusWarning.value = when (langResult) {
            TextToSpeech.LANG_MISSING_DATA ->
                "Voice pack for ${lang.englishName} isn't downloaded yet. Tap 'Install Voice Data' in Android TTS settings if silent."
            TextToSpeech.LANG_NOT_SUPPORTED ->
                "${lang.englishName} voice isn't installed on this device's TTS engine; falling back to default voice."
            else -> null
        }

        engine.setSpeechRate(speechRate.coerceIn(0.6f, 1.6f))
        val params = Bundle()
        val utteranceId = "pesa_tts_${System.currentTimeMillis()}"
        engine.speak(cleaned, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
    }

    fun stop() {
        pendingText = null
        tts?.stop()
        _isSpeaking.value = false
    }

    fun openTtsSettings(context: Context) {
        try {
            val intent = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                val fallback = Intent("com.android.settings.TTS_SETTINGS").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
            } catch (_: Exception) {
            }
        }
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        _isReady.value = false
        _isSpeaking.value = false
    }

    private fun sanitizeForSpeech(text: String): String {
        return text
            .replace("**", "")
            .replace("*", "")
            .replace("•", ",")
            .replace("#", "")
            .replace("—", ", ")
            .replace(Regex("[\\uD83C-\\uDBFF\\uDC00-\\uDFFF]+"), "") // strip surrogate emojis
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    companion object {
        private const val TAG = "VoiceReaderHelper"
    }
}
