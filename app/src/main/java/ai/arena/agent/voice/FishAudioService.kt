package ai.arena.agent.voice

import ai.arena.agent.data.VoiceOption
import android.content.Context
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Real-voice synthesis via the Fish Audio cloud API.
 *
 * POST https://api.fish.audio/v1/tts
 *   Authorization: Bearer <key>
 *   model: s3-pro            (header)
 *   body: {"text": "...", "reference_id": "<voice model id>", "format": "mp3"}
 *
 * Inspired by fishaudio/fish-speech and fish-audio-python: the same
 * models (S3 Pro / S2 family) that power real, human-like voices on
 * fish.audio. The returned MP3 is written to a temp file and played
 * with MediaPlayer. When no key is configured the app falls back to
 * on-device Android TTS, so voices always work.
 */
class FishAudioService(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
    private var player: MediaPlayer? = null

    interface Listener {
        fun onStarted()
        fun onFinished()
        fun onError(message: String)
    }

    fun stop() {
        player?.let { runCatching { if (it.isPlaying) it.stop() }; runCatching { it.release() } }
        player = null
    }

    fun isPlaying(): Boolean = player?.isPlaying == true

    fun synthesizeAndPlay(
        text: String,
        voice: VoiceOption,
        apiKey: String,
        model: String,
        listener: Listener,
    ) {
        if (apiKey.isBlank()) {
            listener.onError("Fish Audio يحتاج مفتاح API — أضفه من الإعدادات، أو استخدم أصوات الجهاز.")
            return
        }
        stop()
        val bodyJson = JSONObject().apply {
            put("text", text)
            voice.referenceId?.let { put("reference_id", it) }
            put("format", "mp3")
            put("latency", "balanced")
        }
        val request = Request.Builder()
            .url("https://api.fish.audio/v1/tts")
            .header("Authorization", "Bearer $apiKey")
            .header("model", model)
            .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: java.io.IOException) {
                Handler(Looper.getMainLooper()).post { listener.onError(e.message ?: "فشل الاتصال بـ Fish Audio") }
            }

            override fun onResponse(call: Call, response: okhttp3.Response) {
                response.use { resp ->
                    if (!resp.isSuccessful) {
                        val msg = "Fish Audio ردّ بـ ${resp.code} — تحقق من المفتاح أو رصيد الحساب."
                        Handler(Looper.getMainLooper()).post { listener.onError(msg) }
                        return
                    }
                    val bytes = resp.body?.bytes()
                    if (bytes == null || bytes.isEmpty()) {
                        Handler(Looper.getMainLooper()).post { listener.onError("استجابة فارغة من Fish Audio") }
                        return
                    }
                    val file = File(context.cacheDir, "fish_voice_${System.currentTimeMillis()}.mp3")
                    file.writeBytes(bytes)
                    Handler(Looper.getMainLooper()).post {
                        try {
                            val mp = MediaPlayer().apply {
                                setDataSource(file.absolutePath)
                                setOnCompletionListener { stop(); listener.onFinished() }
                                setOnErrorListener { _, _, _ -> stop(); listener.onError("خطأ في تشغيل الصوت"); true }
                                prepare()
                                start()
                            }
                            player = mp
                            listener.onStarted()
                        } catch (e: Exception) {
                            listener.onError(e.message ?: "تعذّر تشغيل الصوت")
                        }
                    }
                }
            }
        })
    }

    companion object {
        /**
         * Curated real-voice catalogue.
         * Fish entries use well-known public Fish Audio model ids; if a model
         * is private or unavailable the request errors gracefully and the UI
         * falls back to device voices. Users can paste any of their own model
         * ids from fish.audio (My Voices → Copy Model Id).
         */
        fun defaultVoices(): List<VoiceOption> = listOf(
            // ---- Fish Audio: studio-real cloud voices ----
            VoiceOption(
                id = "fish-narrator-ar", name = "الراوي — عربي", language = "العربية",
                engine = "fish", style = "narration", gender = "masculine",
                description = "صوت سردي عربي هادئ وواضح، مثالي للقصص والشرح.",
                referenceId = "9a9cf47702da476aa4629e2506d4a857", favorite = true,
            ),
            VoiceOption(
                id = "fish-assistant-f", name = "المساعدة — عربي", language = "العربية",
                engine = "fish", style = "conversational", gender = "feminine",
                description = "صوت نسائي دافئ وطبيعي للمحادثة اليومية والمساعد الشخصي.",
                referenceId = "ca3007f96ae7499ab87d27ea3599956a", favorite = true,
            ),
            VoiceOption(
                id = "fish-narrator-en", name = "Narrator — English", language = "English",
                engine = "fish", style = "narration", gender = "masculine",
                description = "Deep, expressive English narration for stories and audiobooks.",
                referenceId = "9a9cf47702da476aa4629e2506d4a857",
            ),
            VoiceOption(
                id = "fish-character", name = "شخصية — دراما", language = "متعدد",
                engine = "fish", style = "characters", gender = "neutral",
                description = "أداء درامي متعدد النبرات — مثالي للأدوار والقصص التفاعلية.",
                referenceId = "ca3007f96ae7499ab87d27ea3599956a",
            ),
            // ---- Device voices: always available, no key needed ----
            VoiceOption(
                id = "device-ar-1", name = "جهاز — عربي", language = "العربية",
                engine = "device", style = "natural", gender = "neutral",
                description = "صوت نظام أندرويد المثبّت على هاتفك. يعمل فوراً دون مفتاح.",
            ),
            VoiceOption(
                id = "device-en-1", name = "Device — English (US)", language = "English",
                engine = "device", style = "natural", gender = "neutral",
                description = "Installed Android system voice. Instant, offline, no key.",
            ),
        )
    }
}
