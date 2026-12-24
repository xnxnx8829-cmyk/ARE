package ai.arena.agent.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.arena.agent.data.ChatMessage
import ai.arena.agent.data.Skill
import ai.arena.agent.ui.AppViewModel
import ai.arena.agent.ui.components.CodeBlock
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentScreen(vm: AppViewModel) {
    val history by vm.history.collectAsState()
    val thinking by vm.isThinking.collectAsState()
    val settings by vm.settings.collectAsState()
    val skills by vm.skills.collectAsState()
    val activeProject by vm.activeProjectId.collectAsState()
    val projects by vm.projects.collectAsState()

    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val project = projects.firstOrNull { it.id == activeProject }

    LaunchedEffect(history.size) {
        if (history.isNotEmpty()) {
            scope.launch { listState.animateScrollToItem(history.lastIndex) }
        }
    }

    // Slash-command suggestions while typing "/..."
    val slashQuery = if (input.startsWith("/")) input.removePrefix("/").lowercase() else null
    val slashMatches = if (slashQuery != null) {
        skills.filter { it.enabled && (it.slashCommand.contains(slashQuery) || it.name.contains(slashQuery)) }.take(6)
    } else emptyList()

    Column(Modifier.fillMaxSize()) {
        // Top bar: active project + model (Claude Code style)
        Surface(tonalElevation = 2.dp) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Build, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        project?.name ?: "بدون مشروع نشط",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    Text(
                        if (settings.hasArenaApi) "Arena API · ${settings.arenaBaseUrl} · ${settings.modelLabel}"
                        else "${settings.modelLabel} · محرك محلي · ${project?.path ?: "اختر مشروعاً من تبويب المشاريع"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                AssistChip(
                    onClick = { vm.clearHistory() },
                    label = { Text("جديد") },
                    leadingIcon = { Icon(Icons.Default.Add, contentDescription = null, Modifier.size(16.dp)) },
                )
            }
        }

        // Suggestions (first run / empty)
        if (history.size <= 1) {
            SuggestionRow { input = it }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(history) { msg -> MessageBubble(msg) }
            if (thinking) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Arena AI يفكّر…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Input bar
        Surface(tonalElevation = 3.dp) {
            Column(Modifier.padding(10.dp)) {
                TextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("اسأل Arena AI… أو اكتب / للمهارات") },
                    shape = RoundedCornerShape(24.dp),
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { if (input.isNotBlank()) { vm.sendMessage(input); input = "" } }),
                    trailingIcon = {
                        IconButton(onClick = { if (input.isNotBlank()) { vm.sendMessage(input); input = "" } }) {
                            Icon(Icons.Default.Send, contentDescription = "إرسال")
                        }
                    },
                )
                if (slashMatches.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        slashMatches.forEach { skill ->
                            AssistChip(
                                onClick = { input = skill.displaySlash + " " },
                                label = { Text(skill.displaySlash) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SuggestionRow(onPick: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf("/android-dev", "أنشئ مشروعاً جديداً", "ما هي مهاراتك؟").forEach { s ->
            FilterChip(selected = false, onClick = { onPick(s) }, label = { Text(s) })
        }
    }
}

@Composable
private fun MessageBubble(msg: ChatMessage) {
    when (msg.role) {
        "user" -> {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(0.85f),
                ) {
                    Text(msg.content, Modifier.padding(12.dp))
                }
            }
        }
        "tool" -> {
            val statusIcon = when (msg.toolStatus) {
                "running" -> Icons.Default.Refresh
                "error" -> Icons.Default.Warning
                else -> Icons.Default.CheckCircle
            }
            Card(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
            ) {
                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(statusIcon, contentDescription = null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(8.dp))
                    Text(msg.toolName ?: "Tool", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
                Text(msg.content, Modifier.padding(horizontal = 10.dp, vertical = 6.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        else -> {
            Row(Modifier.fillMaxWidth()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(0.92f),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Star, contentDescription = null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(6.dp))
                            Text("Arena AI", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                            if (!msg.skillSlug.isNullOrBlank()) {
                                Spacer(Modifier.width(8.dp))
                                AssistChip(onClick = {}, label = { Text("/${msg.skillSlug}") })
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        RichContent(msg.content)
                    }
                }
            }
        }
    }
}

/** Minimal markdown: **bold** and ```code``` fences. */
@Composable
private fun RichContent(text: String) {
    val parts = text.split("```")
    parts.forEachIndexed { idx, part ->
        if (idx % 2 == 1) {
            // code fence: drop language tag line
            val code = part.trimStart('\n').let { it.substringAfter('\n', it) }
            CodeBlock(code.trimEnd())
        } else {
            Text(renderBold(part), fontSize = 14.sp, lineHeight = 21.sp)
        }
        if (idx != parts.lastIndex) Spacer(Modifier.height(8.dp))
    }
}

private fun renderBold(text: String): AnnotatedString = buildAnnotatedString {
    var rest = text
    while (rest.isNotEmpty()) {
        val start = rest.indexOf("**")
        if (start == -1) { append(rest); break }
        append(rest.substring(0, start))
        val end = rest.indexOf("**", start + 2)
        if (end == -1) { append(rest.substring(start)); break }
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
            append(rest.substring(start + 2, end))
        }
        rest = rest.substring(end + 2)
    }
}
