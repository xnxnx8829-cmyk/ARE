package ai.arena.agent.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ai.arena.agent.data.*
import ai.arena.agent.engine.AgentEngine
import ai.arena.agent.voice.FishAudioService
import ai.arena.agent.voice.VoiceService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Single source of truth for the whole app — mirrors how a coding agent
 * keeps one session state (project, skills, history, settings, voices).
 */
class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val store = Store(app.applicationContext)

    private val _settingsFlow = MutableStateFlow(store.loadSettings())
    val settings: StateFlow<AppSettings> = _settingsFlow.asStateFlow()

    private val _projects = MutableStateFlow<List<Project>>(store.loadProjects())
    val projects: StateFlow<List<Project>> = _projects.asStateFlow()

    private val _activeProjectId = MutableStateFlow(store.loadActiveProjectId())
    val activeProjectId: StateFlow<String> = _activeProjectId.asStateFlow()

    private val _skills = MutableStateFlow<List<Skill>>(emptyList())
    val skills: StateFlow<List<Skill>> = _skills.asStateFlow()

    private val _history = MutableStateFlow<List<ChatMessage>>(store.loadHistory())
    val history: StateFlow<List<ChatMessage>> = _history.asStateFlow()

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

    private val _voiceStatus = MutableStateFlow("جاهز")
    val voiceStatus: StateFlow<String> = _voiceStatus.asStateFlow()

    private val _apiTestStatus = MutableStateFlow("")
    val apiTestStatus: StateFlow<String> = _apiTestStatus.asStateFlow()

    val fishService = FishAudioService(app.applicationContext)
    val voiceService = VoiceService(app.applicationContext)

    val voices: List<VoiceOption> = FishAudioService.defaultVoices()

    init {
        val enabled = store.loadEnabledSkills()
        _skills.value = SkillsRepository.load(app.applicationContext, enabled)
        if (_activeProjectId.value.isBlank() && _projects.value.isNotEmpty()) {
            _activeProjectId.value = _projects.value.first().id
            store.saveActiveProjectId(_activeProjectId.value)
        }
        if (_history.value.isEmpty()) {
            _history.value = listOf(
                ChatMessage(
                    role = "assistant",
                    content = "👋 مرحباً! أنا **Arena AI Agent**.\n\nاكتب لي مهمة برمجة، أو استدعِ مهارة بكتابة `/`، أو افتح تبويب «الصوت» لتجربة أصوات حقيقية عبر Fish Audio. المشروع النشط: **${_projects.value.firstOrNull()?.name ?: "—"}**",
                )
            )
            store.saveHistory(_history.value)
        }
        voiceService.init()
    }

    val activeProject: Project?
        get() = _projects.value.firstOrNull { it.id == _activeProjectId.value }

    // ---------- Settings ----------
    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        _settingsFlow.value = transform(_settingsFlow.value)
        store.saveSettings(_settingsFlow.value)
        voiceService.setRateAndPitch(_settingsFlow.value.ttsRate, _settingsFlow.value.ttsPitch)
    }

    // ---------- Projects ----------
    fun createProject(name: String, description: String, path: String) {
        val p = Project(name = name, description = description, path = path)
        _projects.value = _projects.value + p
        store.saveProjects(_projects.value)
        selectProject(p.id)
    }

    fun deleteProject(id: String) {
        _projects.value = _projects.value.filterNot { it.id == id }
        store.saveProjects(_projects.value)
        if (_activeProjectId.value == id) {
            _activeProjectId.value = _projects.value.firstOrNull()?.id ?: ""
            store.saveActiveProjectId(_activeProjectId.value)
        }
    }

    fun selectProject(id: String) {
        _activeProjectId.value = id
        store.saveActiveProjectId(id)
        val updated = _projects.value.map { if (it.id == id) it.touch() else it }
        _projects.value = updated
        store.saveProjects(updated)
    }

    // ---------- Skills ----------
    fun toggleSkill(id: String) {
        val updated = _skills.value.map { if (it.id == id) it.copy(enabled = !it.enabled) else it }
        _skills.value = updated
        store.saveEnabledSkills(updated.filter { it.enabled }.map { it.id }.toSet())
    }

    // ---------- Chat ----------
    fun sendMessage(text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank() || _isThinking.value) return
        _history.value = _history.value + ChatMessage(role = "user", content = trimmed)
        _isThinking.value = true
        if (_settingsFlow.value.hasArenaApi) {
            sendViaArena(trimmed)
        } else {
            sendLocal(trimmed)
        }
    }

    /** On-device fallback engine (offline-first). */
    private fun sendLocal(trimmed: String) {
        viewModelScope.launch {
            delay(450)
            val replies = AgentEngine.respond(
                input = trimmed,
                project = activeProject,
                skills = _skills.value,
                allowTools = _settingsFlow.value.allowToolUse,
                showThinking = _settingsFlow.value.showThinking,
            )
            _history.value = _history.value + replies
            store.saveHistory(_history.value)
            _isThinking.value = false
            val lastAnswer = replies.lastOrNull { it.role == "assistant" }
            if (_settingsFlow.value.autoSpeakReplies && lastAnswer != null) {
                speak(lastAnswer.content)
            }
        }
    }

    /** Streaming Arena API chat with tool-calling rounds. */
    private fun sendViaArena(trimmed: String) {
        val skill = if (trimmed.startsWith("/")) {
            val slug = trimmed.removePrefix("/").takeWhile { it.isLetterOrDigit() || it == '-' }
            _skills.value.firstOrNull { it.slashCommand == slug || it.slug == slug }
        } else null
        val conversation = mutableListOf<ApiMessage>(ApiMessage("system", buildSystemPrompt(skill)))
        _history.value.takeLast(12).forEach { m ->
            when (m.role) {
                "user" -> conversation += ApiMessage("user", m.content)
                "assistant" -> if (m.content.isNotBlank()) conversation += ApiMessage("assistant", m.content)
            }
        }
        arenaChatRound(conversation, roundsLeft = 3)
    }

    private fun buildSystemPrompt(skill: Skill?): String = buildString {
        appendLine("You are Arena AI Agent, a coding agent powered by Arena AI (not Anthropic).")
        appendLine("Active project: ${activeProject?.name ?: "none"} (${activeProject?.path ?: ""}).")
        appendLine("You have tools list_files, read_file, write_file and delete_file that operate on a local sandbox workspace. Use them when the task needs real files.")
        appendLine("Answer concisely in markdown with code blocks when code is needed.")
        if (skill != null) {
            appendLine("Active skill: ${skill.name} (${skill.displaySlash})")
            appendLine(skill.prompt)
        }
        appendLine("Enabled skills: ${_skills.value.filter { it.enabled }.joinToString(", ") { it.displaySlash }}")
    }

    private fun arenaChatRound(conversation: MutableList<ApiMessage>, roundsLeft: Int) {
        val placeholderId = java.util.UUID.randomUUID().toString()
        _history.value = _history.value + ChatMessage(id = placeholderId, role = "assistant", content = "")
        ArenaApiClient.streamChat(_settingsFlow.value, conversation.toList(), object : ArenaApiClient.StreamListener {
            override fun onDelta(text: String) {
                _history.value = _history.value.map { m ->
                    if (m.id == placeholderId) m.copy(content = m.content + text) else m
                }
            }

            override fun onToolCalls(calls: List<ToolCall>) {
                val ctx = getApplication<Application>().applicationContext
                calls.forEach { call ->
                    val result = WorkspaceTools.execute(ctx, call)
                    _history.value = _history.value + ChatMessage(
                        role = "tool",
                        content = result.take(500),
                        toolName = call.name,
                        toolStatus = "done",
                    )
                    conversation += ApiMessage("assistant", "", toolCalls = listOf(call))
                    conversation += ApiMessage("tool", result, toolCallId = call.id)
                }
                store.saveHistory(_history.value)
                if (roundsLeft > 1) {
                    arenaChatRound(conversation, roundsLeft - 1)
                } else {
                    _isThinking.value = false
                    store.saveHistory(_history.value)
                }
            }

            override fun onDone() {
                _isThinking.value = false
                store.saveHistory(_history.value)
                if (_settingsFlow.value.autoSpeakReplies) {
                    val last = _history.value.lastOrNull { it.role == "assistant" && it.id == placeholderId }
                    if (last != null && last.content.isNotBlank()) speak(last.content)
                }
            }

            override fun onError(error: Exception) {
                // Drop the empty placeholder and fall back to the offline engine.
                _history.value = _history.value.filterNot { it.id == placeholderId }
                _history.value = _history.value + ChatMessage(
                    role = "assistant",
                    content = "⚠️ تعذّر الاتصال بـ Arena API (${error.message?.take(80)}) — أجيبك من المحرك المحلي الآن.",
                )
                sendLocal(_history.value.lastOrNull { it.role == "user" }?.content ?: "")
            }
        })
    }

    /** Quick connectivity check against the configured Arena endpoint. */
    fun testApiConnection() {
        val s = _settingsFlow.value
        if (!s.hasArenaApi) {
            _apiTestStatus.value = "أدخل Base URL ومفتاح API وفعّل «استخدام Arena API» أولاً."
            return
        }
        _apiTestStatus.value = "جارٍ اختبار الاتصال…"
        ArenaApiClient.chatOnce(
            s,
            listOf(ApiMessage("user", "Reply with the single word: OK")),
        ) { result ->
            _apiTestStatus.value = result.fold(
                onSuccess = { "✅ متصل بنجاح — الرد: ${it.take(60)}" },
                onFailure = { "❌ فشل الاتصال: ${it.message?.take(120)}" },
            )
        }
    }

    fun clearHistory() {
        _history.value = emptyList()
        store.clearHistory()
    }

    // ---------- Voice ----------
    /** Speak with the best available engine: Fish Audio when configured, else device TTS. */
    fun speak(text: String, voice: VoiceOption? = null) {
        val v = voice ?: voices.firstOrNull { it.id == _settingsFlow.value.selectedVoiceId }
            ?: voices.first()
        val clean = text.replace("**", "").replace("`", "").lines().filter { it.isNotBlank() }.joinToString(" ")
        val useFish = v.engine == "fish" && _settingsFlow.value.hasFishKey &&
            _settingsFlow.value.voiceEngine != "device"
        if (useFish) {
            _voiceStatus.value = "يولّد Fish Audio صوتاً واقعياً…"
            fishService.synthesizeAndPlay(clean, v, _settingsFlow.value.fishApiKey, _settingsFlow.value.fishModel, object : FishAudioService.Listener {
                override fun onStarted() { _voiceStatus.value = "🔊 يبث الآن: ${v.name}" }
                override fun onFinished() { _voiceStatus.value = "جاهز" }
                override fun onError(message: String) {
                    _voiceStatus.value = "⚠️ $message"
                    // Graceful fallback: device voice still speaks.
                    voiceService.speak(clean)
                }
            })
        } else {
            _voiceStatus.value = "🔊 يتحدث بصوت الجهاز: ${v.name}"
            voiceService.speak(clean)
        }
    }

    fun stopVoice() {
        fishService.stop()
        voiceService.stopSpeaking()
        _voiceStatus.value = "جاهز"
    }

    fun setVoiceStatus(s: String) { _voiceStatus.value = s }

    fun activeProjectContext(): Context = getApplication<Application>().applicationContext

    override fun onCleared() {
        super.onCleared()
        fishService.stop()
        voiceService.shutdown()
    }
}
