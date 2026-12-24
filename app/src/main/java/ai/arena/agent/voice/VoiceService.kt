package ai.arena.agent.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * On-device voice: TextToSpeech for speaking, SpeechRecognizer for
 * listening. This is the offline backbone of Live Voice Chat — the
 * same loop open-source voice assistants use (mic → STT → agent → TTS),
 * upgraded with Fish Audio whenever a key is configured.
 */
class VoiceService(private val context: Context) {

    private var tts: TextToSpeech? = null
    private var recognizer: SpeechRecognizer? = null
    private var ttsReady = false

    interface SpeakListener {
        fun onDone()
        fun onError(message: String)
    }

    interface ListenListener {
        fun onPartial(text: String)
        fun onFinal(text: String)
        fun onError(message: String)
        fun onEnd()
    }

    fun init() {
        if (tts != null) return
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                // Prefer an Arabic voice when available.
                val langs = listOf(Locale("ar"), Locale("ar", "EG"), Locale("ar", "SA"), Locale.ENGLISH)
                for (loc in langs) {
                    if (tts?.setLanguage(loc) == TextToSpeech.LANG_AVAILABLE) break
                }
            }
        }
        recognizer = SpeechRecognizer.createSpeechRecognizer(context)
    }

    fun setRateAndPitch(rate: Float, pitch: Float) {
        tts?.setSpeechRate(rate)
        tts?.setPitch(pitch)
    }

    fun speak(text: String, listener: SpeakListener? = null) {
        if (!ttsReady) {
            listener?.onError("محرك النطق لم يجهز بعد — انتظر ثانية ثم حاول.")
            return
        }
        tts?.stop()
        val utteranceId = "arena_tts_" + System.currentTimeMillis()
        val code = tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (code == TextToSpeech.ERROR) listener?.onError("تعذّر النطق")
    }

    fun stopSpeaking() = tts?.stop()

    fun startListening(locale: Locale, listener: ListenListener) {
        if (recognizer == null) init()
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsd: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onPartialResults(results: Bundle?) {
                results?.getStringArrayList("results")?.firstOrNull()
                    ?.let(listener::onPartial)
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onEndOfSpeech() { listener.onEnd() }
            override fun onError(error: Int) {
                listener.onError(
                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "لم أسمع شيئاً واضحاً — حاول مرة أخرى."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "انتهت المهلة دون كلام."
                        else -> "خطأ في التعرف على الصوت ($error)"
                    }
                )
            }
            override fun onResults(results: Bundle?) {
                results?.getStringArrayList("results")?.firstOrNull()
                    ?.let(listener::onFinal)
                    ?: listener.onError("لم أسمع شيئاً واضحاً.")
            }
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale.toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, locale.toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        recognizer?.startListening(intent)
    }

    fun stopListening() = recognizer?.stopListening()

    fun shutdown() {
        recognizer?.destroy(); recognizer = null
        tts?.stop(); tts?.shutdown(); tts = null
        ttsReady = false
    }

    companion object {
        fun defaultLocale(language: String): Locale =
            if (language == "en") Locale.ENGLISH else Locale("ar")
    }
}
