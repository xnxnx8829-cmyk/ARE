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
        val userMsg = ChatMessage(role = "user", content = trimmed)
        _history.value = _history.value + userMsg
        _isThinking.value = true
        viewModelScope.launch {
            delay(450) // simulate Arena model latency / thinking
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
