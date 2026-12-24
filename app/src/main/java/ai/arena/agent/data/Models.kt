package ai.arena.agent.data

import java.util.UUID

/** A workspace the agent works in — the Android equivalent of a Claude Code project folder. */
data class Project(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val description: String = "",
    val path: String = "/workspace",
    val createdAt: Long = System.currentTimeMillis(),
    val accent: String = "#8B7CFF",
    val fileCount: Int = 0,
    val lastOpenedAt: Long = System.currentTimeMillis(),
) {
    fun touch(): Project = copy(lastOpenedAt = System.currentTimeMillis())
}

/**
 * A reusable, production-style agent skill, in the same shape as the
 * Claude Code skill format: a SKILL.md with YAML frontmatter (name,
 * description, version) plus a prompt body and a tool allow-list.
 */
data class Skill(
    val id: String,
    val slug: String,
    val name: String,
    val domain: String,
    val description: String,
    val version: String = "1.0.0",
    val prompt: String,
    val tools: List<String> = emptyList(),
    val slashCommand: String,
    val enabled: Boolean = true,
    val category: String = domain,
) {
    val displaySlash: String get() = "/$slashCommand"

    /** Render the canonical SKILL.md document for this skill. */
    fun toSkillMarkdown(): String = buildString {
        appendLine("---")
        appendLine("name: $slug")
        appendLine("description: $description")
        appendLine("version: $version")
        appendLine("domain: $domain")
        appendLine("tools: ${tools.joinToString(", ")}")
        appendLine("---")
        appendLine()
        appendLine("# $name")
        appendLine()
        appendLine(prompt)
        appendLine()
        appendLine("## أدوات مسموحة / Allowed tools")
        tools.forEach { appendLine("- `$it`") }
    }
}

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: String, // "user" | "assistant" | "tool" | "system"
    val content: String,
    val toolName: String? = null,
    val toolStatus: String? = null, // "running" | "done" | "error"
    val skillSlug: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
)

/** A real speaking voice. [engine] is "fish" (Fish Audio cloud) or "device" (Android TTS). */
data class VoiceOption(
    val id: String,
    val name: String,
    val language: String,
    val engine: String,
    val description: String,
    val referenceId: String? = null, // Fish Audio model id
    val gender: String = "neutral",
    val style: String = "natural",
    val favorite: Boolean = false,
)

data class AppSettings(
    val model: String = "arena-1-pro",
    val themeMode: String = "dark", // "dark" | "light" | "system"
    val language: String = "ar", // "ar" | "en"
    val fishApiKey: String = "",
    val fishModel: String = "s3-pro",
    // Arena AI API (OpenAI-compatible). Empty key = on-device engine.
    val arenaBaseUrl: String = "https://api.arena.ai/v1",
    val arenaApiKey: String = "",
    val useArenaApi: Boolean = false,
    val voiceEngine: String = "auto", // "auto" | "fish" | "device"
    val selectedVoiceId: String = "fish-narrator-ar",
    val ttsRate: Float = 1.0f,
    val ttsPitch: Float = 1.0f,
    val autoSpeakReplies: Boolean = false,
    val showThinking: Boolean = true,
    val allowToolUse: Boolean = true,
    val notifications: Boolean = true,
    val streaming: Boolean = true,
) {
    val hasFishKey: Boolean get() = fishApiKey.isNotBlank()
    val hasArenaApi: Boolean get() = useArenaApi && arenaApiKey.isNotBlank() && arenaBaseUrl.isNotBlank()
    val modelLabel: String get() = when (model) {
        "arena-1-pro" -> "Arena-1 Pro"
        "arena-1-lite" -> "Arena-1 Lite"
        "arena-1-code" -> "Arena-1 Code"
        "arena-voice" -> "Arena Voice (Realtime)"
        else -> model
    }
}

val ARENA_MODELS = listOf(
    "arena-1-pro" to "Arena-1 Pro — الأقوى للمهام المعقدة والبرمجة",
    "arena-1-code" to "Arena-1 Code — مخصص لتوليد ومراجعة الكود",
    "arena-1-lite" to "Arena-1 Lite — سريع وخفيف للمحادثات اليومية",
    "arena-voice" to "Arena Voice — محادثة صوتية فورية (Realtime)",
)

val FISH_MODELS = listOf(
    "s3-pro" to "S3 Pro — جودة استوديو، الأكثر واقعية",
    "s2-pro" to "S2 Pro — صوت عالي الجودة",
    "s2.1-pro" to "S2.1 Pro — أحدث إصدار من عائلة S2",
    "s3-pro-free" to "S3 Pro Free — المستوى المجاني للمطورين",
)
