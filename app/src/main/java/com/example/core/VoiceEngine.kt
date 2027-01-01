package com.example.core

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.domain.AppLanguage
import java.util.Locale
import java.util.UUID

private const val TAG = "VoiceEngine"

class VoiceEngine(
    private val context: Context,
    private val onPartialResult: (String) -> Unit,
    private val onFinalResult: (String) -> Unit,
    private val onRmsChanged: (Float) -> Unit,
    private val onListeningEnded: () -> Unit,
    private val onError: (String, String) -> Unit,
    private val onSpeakingStateChanged: (Boolean) -> Unit
) {
    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var isListening = false
    private var lastLanguage: AppLanguage = AppLanguage.ROMAN_URDU

    init {
        initTts()
    }

    private fun initTts() {
        try {
            textToSpeech = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true
                    applyTtsLocale(lastLanguage)
                    textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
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
                } else {
                    Log.w(TAG, "TextToSpeech init failed with status $status")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize TTS", e)
        }
    }

    private fun applyTtsLocale(language: AppLanguage) {
        val tts = textToSpeech ?: return
        val preferred = if (language == AppLanguage.ROMAN_URDU) {
            listOf(Locale("en", "PK"), Locale("en", "IN"), Locale("en", "US"), Locale.getDefault())
        } else {
            listOf(Locale.US, Locale("en", "PK"), Locale.getDefault())
        }
        for (locale in preferred) {
            val avail = tts.isLanguageAvailable(locale)
            if (avail >= TextToSpeech.LANG_AVAILABLE) {
                tts.language = locale
                break
            }
        }
        tts.setSpeechRate(0.93f)
        tts.setPitch(1.0f)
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

    fun speak(text: String, language: AppLanguage) {
        if (!ttsReady || text.isBlank()) return
        lastLanguage = language
        try {
            applyTtsLocale(language)
            val cleanForSpeech = text
                .replace(Regex("[*_`#\"]+"), "")
                .replace(Regex("\\bFB\\b", RegexOption.IGNORE_CASE), "Facebook")
                .replace(Regex("\\bYT\\b", RegexOption.IGNORE_CASE), "YouTube")
                .replace(Regex("\\bSMS\\b", RegexOption.IGNORE_CASE), "S M S")
                .replace(Regex("\\s+"), " ")
                .trim()
            val utteranceId = UUID.randomUUID().toString()
            textToSpeech?.speak(cleanForSpeech, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        } catch (e: Exception) {
            Log.e(TAG, "TTS speak error", e)
            onSpeakingStateChanged(false)
        }
    }

    fun stopSpeaking() {
        try {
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
                    "Awaaz samajh nahi aayi. Dobara saaf bol kar dekhein." to
                        "Didn't catch that. Please tap the mic and speak again."
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                    "Koi awaaz nahi aayi. Mic daba kar bolein." to
                        "No speech heard. Tap the mic and speak."
                SpeechRecognizer.ERROR_AUDIO ->
                    "Microphone audio ka masla hai. Dobara koshish karein." to
                        "Audio recording error. Please try again."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                    "Microphone ki ijazat zaroori hai." to
                        "Microphone permission is required."
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                    "Offline voice mojood nahi, lekin aap neeche type kar sakte hain." to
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
                    "Koi lafz sunayi nahi diya. Dobara bolein.",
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
