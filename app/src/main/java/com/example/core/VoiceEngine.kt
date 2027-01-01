package com.example.core

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.example.domain.AppLanguage
import com.example.domain.VoicePreference
import java.util.Locale
import java.util.UUID

private const val TAG = "VoiceEngine"
private const val GOOGLE_TTS_PACKAGE = "com.google.android.tts"

class VoiceEngine(
    private val context: Context,
    private val onPartialResult: (String) -> Unit,
    private val onFinalResult: (String) -> Unit,
    private val onRmsChanged: (Float) -> Unit,
    private val onListeningEnded: () -> Unit,
    private val onError: (String, String) -> Unit,
    private val onSpeakingStateChanged: (Boolean) -> Unit,
    private val onVoiceInfoUpdated: (String) -> Unit = {}
) {
    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var isListening = false
    private var lastLanguage: AppLanguage = AppLanguage.ROMAN_URDU
    private var lastVoicePreference: VoicePreference = VoicePreference.AUTO
    private var pendingUtterance: Triple<String, AppLanguage, VoicePreference>? = null
    private var lastAppliedVoiceKey: String? = null

    init {
        initTts()
    }

    private fun initTts() {
        try {
            val engine = preferredTtsEngine()
            val listener = TextToSpeech.OnInitListener { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val tts = textToSpeech ?: return@OnInitListener
                    ttsReady = true

                    // Proper AudioAttributes for crisp assistant speech routing
                    val attrs = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                    tts.setAudioAttributes(attrs)

                    tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            onSpeakingStateChanged(true)
                        }

                        override fun onDone(utteranceId: String?) {
                            onSpeakingStateChanged(false)
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            onSpeakingStateChanged(false)
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            onSpeakingStateChanged(false)
                        }
                    })

                    selectBestVoice(lastLanguage, lastVoicePreference)

                    // Flush any utterance queued before async TTS initialization finished
                    pendingUtterance?.let { (queuedText, queuedLang, queuedPref) ->
                        pendingUtterance = null
                        speak(queuedText, queuedLang, queuedPref)
                    }
                } else {
                    Log.w(TAG, "TextToSpeech init failed with status $status")
                }
            }

            textToSpeech = if (engine != null) {
                TextToSpeech(context.applicationContext, listener, engine)
            } else {
                TextToSpeech(context.applicationContext, listener)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize TTS", e)
        }
    }

    private fun preferredTtsEngine(): String? {
        return try {
            val tempCheck = context.packageManager.getPackageInfo(GOOGLE_TTS_PACKAGE, 0)
            if (tempCheck != null) GOOGLE_TTS_PACKAGE else null
        } catch (_: Exception) {
            null
        }
    }

    fun selectBestVoice(language: AppLanguage, preference: VoicePreference) {
        val tts = textToSpeech ?: return
        if (!ttsReady) {
            lastLanguage = language
            lastVoicePreference = preference
            return
        }

        val cacheKey = "${language.code}|${preference.id}|${NetworkHelper.isOnline(context)}"
        if (cacheKey == lastAppliedVoiceKey) return
        lastAppliedVoiceKey = cacheKey

        val isOnline = NetworkHelper.isOnline(context)
        val wantUrdu = when (preference) {
            VoicePreference.URDU -> true
            VoicePreference.ENGLISH -> false
            VoicePreference.AUTO -> language == AppLanguage.ROMAN_URDU
        }

        try {
            val voices = tts.voices?.filter { voice ->
                voice != null &&
                    voice.locale != null &&
                    voice.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) != true
            }.orEmpty()

            val bestVoice = voices
                .map { voice -> voice to scoreVoice(voice, wantUrdu, isOnline) }
                .filter { it.second > 0 }
                .maxByOrNull { it.second }
                ?.first

            if (bestVoice != null) {
                val res = tts.setVoice(bestVoice)
                if (res == TextToSpeech.SUCCESS) {
                    val qualityLabel = when (bestVoice.quality) {
                        Voice.QUALITY_VERY_HIGH -> "Enhanced"
                        Voice.QUALITY_HIGH -> "High Quality"
                        else -> "Standard"
                    }
                    val locLabel = bestVoice.locale.displayName.ifBlank { bestVoice.locale.toLanguageTag() }
                    onVoiceInfoUpdated("$locLabel • $qualityLabel")
                    tts.setSpeechRate(0.94f)
                    tts.setPitch(1.03f)
                    return
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Voice enumeration failed, falling back to locale", e)
        }

        // Graceful locale fallback
        val fallbackLocales = if (wantUrdu) {
            listOf(Locale("ur", "PK"), Locale("ur"), Locale("en", "PK"), Locale("en", "IN"), Locale.US)
        } else {
            listOf(Locale.US, Locale.UK, Locale("en", "PK"), Locale("en", "IN"), Locale.getDefault())
        }
        for (locale in fallbackLocales) {
            val avail = tts.isLanguageAvailable(locale)
            if (avail >= TextToSpeech.LANG_AVAILABLE) {
                tts.language = locale
                onVoiceInfoUpdated("${locale.displayName} • Standard")
                break
            }
        }
        tts.setSpeechRate(0.94f)
        tts.setPitch(1.03f)
    }

    private fun scoreVoice(voice: Voice, wantUrdu: Boolean, isOnline: Boolean): Int {
        val loc = voice.locale ?: return 0
        val lang = loc.language.lowercase(Locale.ROOT)
        val country = loc.country.uppercase(Locale.ROOT)

        // Locale relevance score
        val localeScore = if (wantUrdu) {
            when {
                lang == "ur" && country == "PK" -> 120
                lang == "ur" && country == "IN" -> 108
                lang == "ur" -> 100
                lang == "en" && country == "PK" -> 76
                lang == "en" && country == "IN" -> 72
                lang == "en" && country == "GB" -> 58
                lang == "en" && country == "US" -> 54
                lang == "en" -> 45
                else -> 0
            }
        } else {
            when {
                lang == "en" && country == "US" -> 120
                lang == "en" && country == "GB" -> 114
                lang == "en" && country == "PK" -> 96
                lang == "en" && country == "IN" -> 90
                lang == "en" -> 78
                else -> 0
            }
        }
        if (localeScore == 0) return 0

        // Quality score — strongly favor natural/high/very-high voices, penalize robotic low voices
        val qualityScore = when (voice.quality) {
            Voice.QUALITY_VERY_HIGH -> 65
            Voice.QUALITY_HIGH -> 50
            Voice.QUALITY_NORMAL -> 25
            Voice.QUALITY_LOW -> -25
            Voice.QUALITY_VERY_LOW -> -60
            else -> 0
        }

        // Network voice handling: prefer enhanced network voices only when online; prefer local when offline
        val networkScore = if (voice.isNetworkConnectionRequired) {
            if (isOnline) 12 else -120
        } else {
            if (isOnline) 6 else 35
        }

        // Slight preference for neural/natural voice names (common in Google TTS)
        val nameLower = voice.name.lowercase(Locale.ROOT)
        val naturalHintBonus = if (
            nameLower.contains("wavenet") ||
            nameLower.contains("neural") ||
            nameLower.contains("network") ||
            nameLower.contains("enhanced") ||
            nameLower.contains("local")
        ) 8 else 0

        return localeScore + qualityScore + networkScore + naturalHintBonus
    }

    fun isSpeechRecognitionAvailable(): Boolean {
        return SpeechRecognizer.isRecognitionAvailable(context)
    }

    fun startListening(language: AppLanguage) {
        lastLanguage = language
        stopSpeaking()

        if (!isSpeechRecognitionAvailable()) {
            onError(
                "Is phone mein awaaz sunne ki sahulat mojood nahi. Neeche likh kar bhejein.",
                "Speech recognition is not available on this device. Please type your command below."
            )
            return
        }

        try {
            if (speechRecognizer == null) {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
                speechRecognizer?.setRecognitionListener(recognitionListener)
            }

            val localeTag = when (language) {
                AppLanguage.ROMAN_URDU -> "ur-PK"
                AppLanguage.ENGLISH -> "en-US"
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
                putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(
                    RecognizerIntent.EXTRA_SUPPORTED_LANGUAGES,
                    arrayListOf("ur-PK", "en-PK", "en-US", Locale.getDefault().toLanguageTag())
                )
            }

            isListening = true
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            isListening = false
            Log.e(TAG, "Error starting SpeechRecognizer", e)
            onError(
                "Mic shuru nahi ho saka. Dobara koshish karein.",
                "Could not start microphone. Please try again."
            )
        }
    }

    fun stopListening() {
        try {
            if (isListening) {
                speechRecognizer?.stopListening()
                isListening = false
            }
        } catch (_: Exception) {
            isListening = false
        }
    }

    fun cancelListening() {
        try {
            speechRecognizer?.cancel()
            isListening = false
        } catch (_: Exception) {
            isListening = false
        }
    }

    fun speak(
        text: String,
        language: AppLanguage,
        voicePreference: VoicePreference = lastVoicePreference
    ) {
        if (text.isBlank()) return
        lastLanguage = language
        lastVoicePreference = voicePreference

        if (!ttsReady) {
            pendingUtterance = Triple(text, language, voicePreference)
            return
        }

        try {
            selectBestVoice(language, voicePreference)
            val cleanForSpeech = formatForNaturalSpeech(text)
            val utteranceId = UUID.randomUUID().toString()
            textToSpeech?.speak(cleanForSpeech, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        } catch (e: Exception) {
            Log.e(TAG, "TTS speak error", e)
            onSpeakingStateChanged(false)
        }
    }

    fun previewVoice(voicePreference: VoicePreference, language: AppLanguage) {
        lastAppliedVoiceKey = null // force fresh voice pick
        val sample = when (voicePreference) {
            VoicePreference.URDU -> "Assalam-o-Alaikum Khan! Main Marwat Voice Assistant hoon, aap ki madad ke liye tayyar."
            VoicePreference.ENGLISH -> "Assalam-o-Alaikum Khan! I am Marwat Voice Assistant, ready to help you."
            VoicePreference.AUTO -> if (language == AppLanguage.ROMAN_URDU) {
                "Assalam-o-Alaikum Khan! Main Marwat Voice Assistant hoon, aap ki madad ke liye tayyar."
            } else {
                "Assalam-o-Alaikum Khan! I am Marwat Voice Assistant, ready to help you."
            }
        }
        speak(sample, language, voicePreference)
    }

    private fun formatForNaturalSpeech(text: String): String {
        return text
            .replace(Regex("[*_`#\"]+"), "")
            .replace(Regex("\\bFB\\b", RegexOption.IGNORE_CASE), "Facebook")
            .replace(Regex("\\bYT\\b", RegexOption.IGNORE_CASE), "YouTube")
            .replace(Regex("\\bSMS\\b", RegexOption.IGNORE_CASE), "S M S")
            .replace(Regex("\\bSIM\\b", RegexOption.IGNORE_CASE), "sim")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun stopSpeaking() {
        try {
            pendingUtterance = null
            textToSpeech?.stop()
            onSpeakingStateChanged(false)
        } catch (_: Exception) {
            onSpeakingStateChanged(false)
        }
    }

    fun release() {
        try {
            speechRecognizer?.destroy()
            speechRecognizer = null
        } catch (_: Exception) {
        }
        try {
            pendingUtterance = null
            textToSpeech?.stop()
            textToSpeech?.shutdown()
            textToSpeech = null
            ttsReady = false
        } catch (_: Exception) {
        }
    }

    private val recognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onRmsChanged(rmsdB: Float) {
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            onRmsChanged(normalized)
        }

        override fun onEndOfSpeech() {
            isListening = false
            onListeningEnded()
        }

        override fun onError(error: Int) {
            isListening = false
            onRmsChanged(0f)
            val (urMsg, enMsg) = when (error) {
                SpeechRecognizer.ERROR_NO_MATCH ->
                    "Awaaz samajh nahi aayi. Dobara bolein." to
                        "Didn't catch that. Please tap the mic and speak again."
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                    "Koi awaaz nahi aayi. Mic daba kar bolein." to
                        "No speech heard. Tap the mic and speak."
                SpeechRecognizer.ERROR_AUDIO ->
                    "Mic mein masla hai. Dobara koshish karein." to
                        "Audio error. Please try again."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                    "Microphone ki ijazat zaroori hai." to
                        "Microphone permission is required."
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                    "Voice network nahi mila. Neeche likh kar bhejein." to
                        "Voice network unavailable. You can type your command below."
                else ->
                    "Mic band ho gaya. Dobara koshish karein." to
                        "Speech recognition stopped. Please try again."
            }
            onError(urMsg, enMsg)
        }

        override fun onResults(results: Bundle?) {
            isListening = false
            onRmsChanged(0f)
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val best = matches?.firstOrNull()?.trim().orEmpty()
            if (best.isNotEmpty()) {
                onFinalResult(best)
            } else {
                onError(
                    "Koi lafz nahi suna. Dobara bolein.",
                    "No words recognized. Please try again."
                )
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val partial = matches?.firstOrNull()?.trim().orEmpty()
            if (partial.isNotEmpty()) {
                onPartialResult(partial)
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }
}
