package ai.arena.agent.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ai.arena.agent.data.Skill
import ai.arena.agent.data.SkillsRepository
import ai.arena.agent.ui.AppViewModel
import ai.arena.agent.ui.components.SectionHeader

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkillsScreen(vm: AppViewModel) {
    val skills by vm.skills.collectAsState()
    var query by remember { mutableStateOf("") }
    var domain by remember { mutableStateOf("الكل") }
    var selected by remember { mutableStateOf<Skill?>(null) }

    val domains = SkillsRepository.domains(skills)
    val filtered = skills.filter { s ->
        (domain == "الكل" || s.domain == domain) &&
            (query.isBlank() || s.name.contains(query) || s.description.contains(query) || s.slashCommand.contains(query, ignoreCase = true))
    }

    Column(Modifier.fillMaxSize()) {
        SectionHeader(
            title = "مكتبة المهارات",
            subtitle = "مهارات قابلة لإعادة الاستخدام بصيغة SKILL.md — نفس فكرة مكتبة Claude Code، بعقل Arena AI.",
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("ابحث في المهارات…") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = RoundedCornerShape(16.dp),
        )
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            domains.forEach { d ->
                FilterChip(selected = d == domain, onClick = { domain = d }, label = { Text(d) })
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "${filtered.size} مهارة · ${skills.count { it.enabled }} مفعّلة",
            Modifier.padding(horizontal = 16.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(filtered) { skill ->
                SkillCard(
                    skill = skill,
                    onToggle = { vm.toggleSkill(skill.id) },
                    onOpen = { selected = skill },
                )
            }
        }
    }

    selected?.let { skill ->
        SkillDetailDialog(
            skill = skill,
            onDismiss = { selected = null },
            onToggle = { vm.toggleSkill(skill.id) },
        )
    }
}

@Composable
private fun SkillCard(skill: Skill, onToggle: () -> Unit, onOpen: () -> Unit) {
    Card(onClick = onOpen, shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(40.dp),
            ) {
                Icon(Icons.Default.Star, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(10.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(skill.name, fontWeight = FontWeight.Bold)
                Text(
                    "${skill.domain} · ${skill.displaySlash} · v${skill.version}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    skill.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
            Switch(checked = skill.enabled, onCheckedChange = { onToggle() })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SkillDetailDialog(skill: Skill, onDismiss: () -> Unit, onToggle: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${skill.name}  ${skill.displaySlash}") },
        text = {
            Column {
                Text(skill.description)
                Spacer(Modifier.height(10.dp))
                Text("أدوات مسموحة: ${skill.tools.joinToString(" · ").ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                ) {
                    Text(
                        skill.toSkillMarkdown(),
                        Modifier.padding(12.dp),
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onToggle(); onDismiss() }) {
                Text(if (skill.enabled) "تعطيل المهارة" else "تفعيل المهارة")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } },
    )
}
