package ai.arena.agent.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local persistence (SharedPreferences + org.json). Keeps the app
 * dependency-light and fully offline-capable; everything the agent
 * knows lives on the device, exactly like a local coding agent.
 */
class Store(context: Context) {

    private val prefs = context.getSharedPreferences("arena_agent_prefs", Context.MODE_PRIVATE)

    // ---------- Settings ----------
    fun loadSettings(): AppSettings {
        val raw = prefs.getString("settings", null) ?: return AppSettings()
        return runCatching {
            val j = JSONObject(raw)
            AppSettings(
                model = j.optString("model", "arena-1-pro"),
                themeMode = j.optString("themeMode", "dark"),
                language = j.optString("language", "ar"),
                fishApiKey = j.optString("fishApiKey", ""),
                fishModel = j.optString("fishModel", "s3-pro"),
                arenaBaseUrl = j.optString("arenaBaseUrl", "https://api.arena.ai/v1"),
                arenaApiKey = j.optString("arenaApiKey", ""),
                useArenaApi = j.optBoolean("useArenaApi", false),
                voiceEngine = j.optString("voiceEngine", "auto"),
                selectedVoiceId = j.optString("selectedVoiceId", "fish-narrator-ar"),
                ttsRate = j.optDouble("ttsRate", 1.0).toFloat(),
                ttsPitch = j.optDouble("ttsPitch", 1.0).toFloat(),
                autoSpeakReplies = j.optBoolean("autoSpeakReplies", false),
                showThinking = j.optBoolean("showThinking", true),
                allowToolUse = j.optBoolean("allowToolUse", true),
                notifications = j.optBoolean("notifications", true),
                streaming = j.optBoolean("streaming", true),
            )
        }.getOrDefault(AppSettings())
    }

    fun saveSettings(s: AppSettings) {
        val j = JSONObject().apply {
            put("model", s.model); put("themeMode", s.themeMode); put("language", s.language)
            put("fishApiKey", s.fishApiKey); put("fishModel", s.fishModel)
            put("voiceEngine", s.voiceEngine); put("selectedVoiceId", s.selectedVoiceId)
            put("ttsRate", s.ttsRate.toDouble()); put("ttsPitch", s.ttsPitch.toDouble())
            put("autoSpeakReplies", s.autoSpeakReplies); put("showThinking", s.showThinking)
            put("allowToolUse", s.allowToolUse); put("notifications", s.notifications)
            put("streaming", s.streaming)
        }
        prefs.edit().putString("settings", j.toString()).apply()
    }

    // ---------- Projects ----------
    fun loadProjects(): MutableList<Project> {
        val raw = prefs.getString("projects", null) ?: return defaultProjects().toMutableList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val j = arr.getJSONObject(i)
                Project(
                    id = j.optString("id"), name = j.optString("name"),
                    description = j.optString("description"), path = j.optString("path"),
                    createdAt = j.optLong("createdAt"), accent = j.optString("accent"),
                    fileCount = j.optInt("fileCount"), lastOpenedAt = j.optLong("lastOpenedAt"),
                )
            }.toMutableList()
        }.getOrDefault(defaultProjects().toMutableList())
    }

    fun saveProjects(list: List<Project>) {
        val arr = JSONArray().apply {
            list.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id); put("name", p.name); put("description", p.description)
                    put("path", p.path); put("createdAt", p.createdAt); put("accent", p.accent)
                    put("fileCount", p.fileCount); put("lastOpenedAt", p.lastOpenedAt)
                })
            }
        }
        prefs.edit().putString("projects", arr.toString()).apply()
    }

    fun loadActiveProjectId(): String = prefs.getString("active_project", "") ?: ""

    fun saveActiveProjectId(id: String) {
        prefs.edit().putString("active_project", id).apply()
    }

    // ---------- Skills: enabled overrides only (catalog ships in assets) ----------
    fun loadEnabledSkills(): Set<String> =
        prefs.getStringSet("enabled_skills", null) ?: defaultEnabled()

    fun saveEnabledSkills(set: Set<String>) {
        prefs.edit().putStringSet("enabled_skills", set).apply()
    }

    // ---------- Chat history ----------
    fun loadHistory(): List<ChatMessage> {
        val raw = prefs.getString("history", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val j = arr.getJSONObject(i)
                ChatMessage(
                    id = j.optString("id"), role = j.optString("role"),
                    content = j.optString("content"),
                    toolName = j.optString("toolName").ifBlank { null },
                    toolStatus = j.optString("toolStatus").ifBlank { null },
                    skillSlug = j.optString("skillSlug").ifBlank { null },
                    timestamp = j.optLong("timestamp"),
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveHistory(list: List<ChatMessage>) {
        val arr = JSONArray().apply {
            list.takeLast(120).forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id); put("role", m.role); put("content", m.content)
                    put("toolName", m.toolName ?: ""); put("toolStatus", m.toolStatus ?: "")
                    put("skillSlug", m.skillSlug ?: ""); put("timestamp", m.timestamp)
                })
            }
        }
        prefs.edit().putString("history", arr.toString()).apply()
    }

    fun clearHistory() = prefs.edit().remove("history").apply()

    companion object {
        fun defaultProjects(): List<Project> = listOf(
            Project(
                name = "Arena Agent — التطبيق",
                description = "مشروع تطبيق Arena AI Agent نفسه: وكيل برمجة مع مهارات وأصوات حقيقية.",
                path = "/workspace/arena-agent",
                accent = "#8B7CFF", fileCount = 42,
            ),
            Project(
                name = "موقع شخصي",
                description = "موقع تعريفي سريع بـ HTML/CSS/JS مع نشر تلقائي.",
                path = "/workspace/personal-site",
                accent = "#2DD4BF", fileCount = 6,
            ),
            Project(
                name = "بوت محادثة صوتية",
                description = "وكيل صوتي بالعربية باستخدام Fish Speech + Whisper.",
                path = "/workspace/voice-bot",
                accent = "#FB923C", fileCount = 11,
            ),
        )

        fun defaultEnabled(): Set<String> = setOf(
            "code-review", "debug-assistant", "web-dev", "android-dev",
            "prompt-engineer", "brainstorm", "project-planner", "voice-designer",
        )
    }
}
