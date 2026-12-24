package ai.arena.agent.data

import android.content.Context
import org.json.JSONArray

/** Loads the bundled skills catalog (assets/skills.json) and applies enabled-state overrides. */
object SkillsRepository {

    fun load(context: Context, enabledOverrides: Set<String>? = null): List<Skill> {
        val raw = runCatching {
            context.assets.open("skills.json").bufferedReader().use { it.readText() }
        }.getOrNull() ?: return fallbackSkills()

        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val j = arr.getJSONObject(i)
                val tools = JSONArray().apply { j.optJSONArray("tools")?.let { for (k in 0 until it.length()) put(it.getString(k)) } }
                Skill(
                    id = j.getString("id"),
                    slug = j.getString("slug"),
                    name = j.getString("name"),
                    domain = j.getString("domain"),
                    description = j.getString("description"),
                    version = j.optString("version", "1.0.0"),
                    prompt = j.getString("prompt"),
                    tools = (0 until tools.length()).map { tools.getString(it) },
                    slashCommand = j.getString("slashCommand"),
                    enabled = enabledOverrides?.contains(j.getString("id")) ?: true,
                )
            }
        }.getOrDefault(fallbackSkills())
    }

    fun domains(skills: List<Skill>): List<String> =
        listOf("الكل") + skills.map { it.domain }.distinct()

    fun fallbackSkills(): List<Skill> = listOf(
        Skill(
            id = "code-review", slug = "code-review", name = "مراجعة الكود",
            domain = "الهندسة", description = "مراجعة احترافية للكود: الأخطاء، الأمان، والأداء.",
            prompt = "راجع الكود المقدم بصرامة مهنية: حدّد الأخطاء المنطقية، ثغرات الأمان، مشاكل الأداء، واقترح إصلاحات عملية مع أمثلة كود.",
            tools = listOf("Read", "Edit", "Bash"), slashCommand = "code-review",
        ),
    )
}
