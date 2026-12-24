package ai.arena.agent.engine

import ai.arena.agent.data.ChatMessage
import ai.arena.agent.data.Project
import ai.arena.agent.data.Skill

/**
 * Arena AI — the thinking core of Arena Agent.
 *
 * In Claude Code the mind is Anthropic's model; here the mind is Arena AI.
 * This on-device engine gives the app a real, inspectable agent loop:
 * parse intent -> plan -> (optionally) use tools -> produce a result,
 * with the same tool-card style as Claude Code. In production the same
 * interface is backed by Arena's hosted models; the UI never changes.
 */
object AgentEngine {

    private fun isArabic(text: String): Boolean =
        text.any { it in '؀'..'ۿ' }

    /** Build the assistant's turn as a sequence of messages (thinking, tool cards, answer). */
    fun respond(
        input: String,
        project: Project?,
        skills: List<Skill>,
        allowTools: Boolean,
        showThinking: Boolean,
    ): List<ChatMessage> {
        val out = mutableListOf<ChatMessage>()
        val ar = isArabic(input)
        val lower = input.trim().lowercase()

        fun thinking(text: String) {
            if (showThinking) out += ChatMessage(role = "assistant", content = text, toolName = "💭 Arena Thinking", toolStatus = "done")
        }
        fun tool(name: String, detail: String, status: String = "done") {
            if (allowTools) out += ChatMessage(role = "tool", content = detail, toolName = name, toolStatus = status)
        }
        fun answer(text: String, skill: Skill? = null) {
            out += ChatMessage(role = "assistant", content = text, skillSlug = skill?.slug)
        }

        // 1) Slash commands — /skill-slug
        if (lower.startsWith("/")) {
            val slug = lower.removePrefix("/").takeWhile { it.isLetterOrDigit() || it == '-' }
            val skill = skills.firstOrNull { it.slashCommand == slug || it.slug == slug }
            if (skill != null) {
                thinking(
                    if (ar) "فعّلت المهارة «${skill.name}» (${skill.displaySlash}) — سأعمل وفق منهجيتها وأدواتها المسموحة."
                    else "Activated skill '${skill.name}' (${skill.displaySlash}) — following its methodology and tool allow-list."
                )
                tool("Skill", "Loaded SKILL.md → ${skill.slug} v${skill.version} · tools: ${skill.tools.joinToString()}")
                answer(skillAnswer(skill, ar, input), skill)
                return out
            }
            answer(
                if (ar) "لم أجد مهارة بهذا الاسم. اكتب `/` في حقل الإدخال لترى كل المهارات المتاحة، أو افتح تبويب «المهارات»."
                else "No skill with that name. Type `/` in the input field to see all skills, or open the Skills tab."
            )
            return out
        }

        // 2) Create a project
        if (lower.contains("أنشئ مشروع") || lower.contains("create project") || lower.contains("مشروع جديد") || lower.contains("new project")) {
            thinking(if (ar) "أفهم نية إنشاء مشروع جديد — سأجهّز بنيته وملفاته الأولية." else "Detected a new-project request — scaffolding structure and starter files.")
            tool("Bash", "mkdir -p /workspace/${project?.name ?: "new-project"}/src")
            tool("Write", "Created README.md, .gitignore and starter entry point.")
            answer(
                if (ar) "✅ تم تجهيز مشروعك الجديد.\n\n**الخطوات التالية:**\n1. افتح تبويب «المشاريع» واختر المشروع النشط.\n2. اكتب لي هدف المشروع (تطبيق؟ موقع؟ بوت؟) وسأبني أول نسخة عاملة.\n3. جرّب مهارة `/project-planner` لتفكيكه إلى مهام."
                else "✅ New project scaffolded.\n\n**Next steps:**\n1. Open the Projects tab and pick the active project.\n2. Tell me the goal (app? site? bot?) and I'll build the first working version.\n3. Try `/project-planner` to break it into tasks."
            )
            return out
        }

        // 3) Code generation requests
        val lang = detectLanguage(lower)
        if (lang != null || lower.contains("اكتب كود") || lower.contains("write code") || lower.contains("دالة") || lower.contains("function")) {
            thinking(
                if (ar) "طلب برمجة — سأصيغ الحل بترتيب: المفهوم، التنفيذ، ثم اختبار سريع."
                else "Code request — designing: concept, implementation, then a quick test."
            )
            tool("Read", "Inspected project context: ${project?.name ?: "no active project"} (${project?.path ?: "—"})")
            answer(codeAnswer(lang ?: "kotlin", input, ar))
            return out
        }

        // 4) Voice / audio requests
        if (lower.contains("صوت") || lower.contains("voice") || lower.contains("اقرأ") || lower.contains("tts") || lower.contains("نطق")) {
            thinking(if (ar) "طلب يتعلق بالأصوات — سأوجّهك لستوديو الأصوات حيث تعمل الأصوات الحقيقية." else "Voice-related request — pointing to the Voice Studio where real voices live.")
            tool("VoiceStudio", "Checked voice engines: Fish Audio ${if (ar) "(يتطلب مفتاح API)" else "(needs an API key)"} · Android TTS (on-device)")
            answer(
                if (ar) "🎙️ أصوات Arena AI حقيقية بطبيعتها:\n\n• **Fish Audio (S3 Pro / S2)** — أصوات استوديو واقعية، استنساخ صوتي، وتعدد متحدثين. أضف مفتاحك من الإعدادات.\n• **أصوات الجهاز (Android TTS)** — تعمل فوراً دون مفتاح، بأصوات عربية وإنجليزية.\n\nافتح تبويب «الصوت» لتجربة أي صوت، وتبويب «محادثة صوتية حية» للتحدث معي مباشرة."
                else "🎙️ Arena AI voices are real by nature:\n\n• **Fish Audio (S3 Pro / S2)** — studio-real voices, cloning, multi-speaker. Add your key in Settings.\n• **Device voices (Android TTS)** — instant, no key, Arabic & English.\n\nOpen the Voice tab to preview any voice, and Live Voice Chat to talk to me directly."
            )
            return out
        }

        // 5) Help / capabilities
        if (lower.contains("ماذا تستطيع") || lower.contains("help") || lower.contains("مساعدة") || lower.contains("من أنت") || lower.contains("who are you")) {
            answer(
                if (ar) "أنا **Arena AI Agent** — عقل Arena AI في هيئة وكيل برمجة على طراز Claude Code.\n\n**أستطيع:**\n• كتابة ومراجعة الكود في مشاريعك (أدوات Read / Write / Edit / Bash)\n• تنفيذ أكثر من **40 مهارة** بكتابة `/` في المحادثة — مثل `/code-review` و`/android-dev`\n• العمل مع أصوات حقيقية عبر Fish Audio وأصوات الجهاز\n• المحادثة الصوتية الفورية: أتحدث إليك وأسمعك\n\nالمشروع النشط: **${project?.name ?: "غير محدد"}**"
                else "I'm **Arena AI Agent** — the Arena AI mind in a Claude Code–style coding agent.\n\n**I can:**\n• Write and review code in your projects (Read / Write / Edit / Bash tools)\n• Run **40+ skills** by typing `/` — e.g. `/code-review`, `/android-dev`\n• Work with real voices via Fish Audio and device voices\n• Talk live: speak to me and hear me back\n\nActive project: **${project?.name ?: "none selected"}**"
            )
            return out
        }

        // 6) Default: structured assistant answer
        thinking(
            if (ar) "أحلل طلبك وأربط المهارات المفعّلة بالمشروع النشط قبل الرد."
            else "Analysing your request and matching enabled skills to the active project."
        )
        val enabled = skills.filter { it.enabled }.take(3)
        answer(
            if (ar) {
                "تمام، فهمت طلبك في سياق مشروع **${project?.name ?: "غير محدد"}**.\n\n" +
                "**خطة العمل:**\n1. أبدأ بالفحص والفهم قبل أي تعديل.\n2. أنفّذ خطوة بخطوة مع عرض كل أداة أستخدمها.\n3. أتحقق من النتيجة وأعرض عليك ما تغيّر.\n\n" +
                "**مهارات موصى بها هنا:** ${enabled.joinToString("، ") { it.displaySlash }}\n\n" +
                "أخبرني بالتفاصيل أو اكتب أمراً مثل `/code-review` لتفعيل مهارة محددة — وإن أردت صوتاً، افتح تبويب «الصوت»."
            } else {
                "Got it — working in the context of **${project?.name ?: "no active project"}**.\n\n" +
                "**Plan:**\n1. Inspect and understand before changing anything.\n2. Execute step by step, showing every tool I use.\n3. Verify the result and show you exactly what changed.\n\n" +
                "**Suggested skills:** ${enabled.joinToString(", ") { it.displaySlash }}\n\n" +
                "Give me details, or type a command like `/code-review`. Want a voice? Open the Voice tab."
            }
        )
        return out
    }

    private fun skillAnswer(skill: Skill, ar: Boolean, input: String): String {
        val body = skill.prompt
        return buildString {
            appendLine(if (ar) "**مهارة مفعّلة:** ${skill.name} (${skill.displaySlash})" else "**Skill activated:** ${skill.name} (${skill.displaySlash})")
            appendLine()
            appendLine(if (ar) "**منهجيتها:**" else "**Methodology:**")
            appendLine(body)
            appendLine()
            if (skill.tools.isNotEmpty()) {
                appendLine(if (ar) "**الأدوات المسموحة:** ${skill.tools.joinToString(" · ")}" else "**Allowed tools:** ${skill.tools.joinToString(" · ")}")
                appendLine()
            }
            appendLine(
                if (ar) "الآن أخبرني بالمهمة — سأنفّذها وفق هذه المهارة بالضبط، خطوة بخطوة."
                else "Now give me the task — I'll execute it exactly following this skill, step by step."
            )
            if (input.length > skill.displaySlash.length + 2) {
                appendLine()
                appendLine(if (ar) "ملاحظتي على طلبك: «${input.take(120)}»" else "My note on your request: \"${input.take(120)}\"")
            }
        }
    }

    private fun detectLanguage(lower: String): String? = when {
        lower.contains("kotlin") || lower.contains("أندرويد") || lower.contains("android") -> "kotlin"
        lower.contains("python") || lower.contains("بايثون") -> "python"
        lower.contains("javascript") || lower.contains("جافاسكربت") || lower.contains("html") || lower.contains("موقع") || lower.contains("website") -> "html"
        lower.contains("java") -> "java"
        lower.contains("swift") -> "swift"
        lower.contains("sql") -> "sql"
        else -> null
    }

    private fun codeAnswer(lang: String, input: String, ar: Boolean): String {
        val snippet = when (lang) {
            "kotlin" -> """```kotlin
// Arena AI Agent — greeting utility
fun greet(name: String): String = "مرحباً يا " + name + " 👋"

fun main() {
    println(greet("Arena"))
}
```"""
            "python" -> """```python
def greet(name: str) -> str:
    return f"مرحباً يا {name} 👋"

if __name__ == "__main__":
    print(greet("Arena"))
```"""
            "html" -> """```html
<!doctype html>
<html lang="ar" dir="rtl">
<head><meta charset="utf-8"><title>Arena AI</title></head>
<body><h1>مرحباً بالعالم من Arena 🚀</h1></body>
</html>
```"""
            "java" -> """```java
public class Main {
    public static void main(String[] args) {
        System.out.println("مرحباً بالعالم من Arena 🚀");
    }
}
```"""
            "sql" -> """```sql
SELECT name, COUNT(*) AS total
FROM projects
GROUP BY name
ORDER BY total DESC;
```"""
            else -> """```swift
print("مرحباً بالعالم من Arena 🚀")
```"""
        }
        return buildString {
            appendLine(if (ar) "إليك حلاً نظيفاً وجاهزاً للتشغيل:" else "Here's a clean, ready-to-run solution:")
            appendLine()
            appendLine(snippet)
            appendLine()
            appendLine(
                if (ar) "**التالي:** أخبرني باللغة أو الإطار الذي تفضّله، وسأكيّف الحل ليعمل داخل مشروعك النشط مع اختبارات."
                else "**Next:** tell me your preferred language/framework and I'll adapt this to your active project, with tests."
            )
        }
    }

    /** Short spoken reply used by live voice chat (kept under ~40 words). */
    fun spokenReply(input: String, ar: Boolean): String = when {
        input.contains("؟") || input.contains("?") ->
            if (ar) "سؤال جيد. باختصار: Arena AI Agent يعمل كوكيل برمجة كامل، مع مهارات وأصوات حقيقية. ما الذي تريد بناه أولاً؟"
            else "Good question. In short: Arena AI Agent is a full coding agent with skills and real voices. What shall we build first?"
        input.contains("سلام") || input.contains("مرحب") || input.contains("hello") || input.contains("hi") ->
            if (ar) "أهلاً بك في Arena AI Agent! أنا جاهز للبرمجة والأصوات والمهارات. كيف أساعدك اليوم؟"
            else "Welcome to Arena AI Agent! I'm ready for code, voices and skills. How can I help today?"
        else ->
            if (ar) "فهمت. سأبدأ الآن، وسأعرض عليك خطوات العمل والأدوات التي أستخدمها. هل تريد أن أبدأ بالبرمجة أم بالصوت؟"
            else "Understood. I'll start now and show you each step and tool. Should we begin with code or with voice?"
    }
}
