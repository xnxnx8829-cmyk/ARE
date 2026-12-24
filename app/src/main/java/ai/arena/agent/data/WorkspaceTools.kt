package ai.arena.agent.data

import android.content.Context
import java.io.File
import java.io.IOException

/**
 * Local sandbox workspace the Arena model can actually touch through
 * tool calls (list_files / read_file / write_file / delete_file).
 * Everything stays inside filesDir/workspace — no path escapes.
 */
object WorkspaceTools {

    fun root(context: Context): File =
        File(context.filesDir, "workspace").apply { mkdirs() }

    /** Resolve a model-supplied path safely inside the workspace root. */
    fun safeFile(context: Context, path: String): File? {
        val rel = path.replace('\\', '/').trim().trimStart('/')
        if (rel.isBlank() || rel.split('/').any { it == ".." }) return null
        val root = root(context).canonicalFile
        val file = File(root, rel).canonicalFile
        return if (file.path.startsWith(root.path + File.separator)) file else null
    }

    fun execute(context: Context, call: ToolCall): String = runCatching {
        val args = org.json.JSONObject(call.arguments.ifBlank { "{}" })
        when (call.name) {
            "list_files" -> {
                val out = mutableListOf<String>()
                root(context).walkTopDown()
                    .filter { it.isFile && it != root(context) }
                    .take(200)
                    .forEach { out += root(context).toURI().relativize(it.toURI()).path }
                if (out.isEmpty()) "Workspace is empty." else out.joinToString("\n")
            }
            "read_file" -> {
                val f = safeFile(context, args.optString("path")) ?: return@runCatching "Error: invalid path"
                if (!f.exists()) "Error: file not found: ${args.optString("path")}"
                else f.readText().take(20_000)
            }
            "write_file" -> {
                val f = safeFile(context, args.optString("path")) ?: return@runCatching "Error: invalid path"
                f.parentFile?.mkdirs()
                f.writeText(args.optString("content"))
                "OK: wrote ${f.length()} bytes to ${args.optString("path")}"
            }
            "delete_file" -> {
                val f = safeFile(context, args.optString("path")) ?: return@runCatching "Error: invalid path"
                if (f.delete()) "OK: deleted ${args.optString("path")}" else "Error: could not delete ${args.optString("path")}"
            }
            else -> "Error: unknown tool ${call.name}"
        }
    }.getOrElse { e -> "Error: ${e.message ?: e.javaClass.simpleName}" }
}
