package ai.arena.agent.ui.screens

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ai.arena.agent.data.Project
import ai.arena.agent.ui.AppViewModel
import ai.arena.agent.ui.components.SectionHeader

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectsScreen(vm: AppViewModel) {
    val projects by vm.projects.collectAsState()
    val activeId by vm.activeProjectId.collectAsState()
    var showCreate by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var path by remember { mutableStateOf("/workspace/") }

    Column(Modifier.fillMaxSize()) {
        SectionHeader(
            title = "المشاريع",
            subtitle = "مساحات عمل الوكيل — يختارها Arena AI كسياق لكل مهمة، تماماً كالمجلدات في Claude Code.",
        )
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Card(
                    onClick = { showCreate = true },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text("مشروع جديد", fontWeight = FontWeight.Bold)
                    }
                }
            }
            items(projects) { p ->
                ProjectCard(
                    project = p,
                    isActive = p.id == activeId,
                    onSelect = { vm.selectProject(p.id) },
                    onDelete = { vm.deleteProject(p.id) },
                )
            }
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("مشروع جديد") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم المشروع") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("الوصف (اختياري)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = path, onValueChange = { path = it }, label = { Text("المسار") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        vm.createProject(name.trim(), description.trim(), path.ifBlank { "/workspace/${name.trim()}" })
                        showCreate = false; name = ""; description = ""
                    },
                ) { Text("إنشاء") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("إلغاء") } },
        )
    }
}

@Composable
private fun ProjectCard(
    project: Project,
    isActive: Boolean,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        onClick = onSelect,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        ),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = Color(android.graphics.Color.parseColor(project.accent)), shape = RoundedCornerShape(8.dp), modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Home, contentDescription = null, tint = Color.White, modifier = Modifier.padding(8.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(project.name, fontWeight = FontWeight.Bold)
                    Text(project.path, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (isActive) {
                    AssistChip(onClick = {}, label = { Text("نشط") }, leadingIcon = { Icon(Icons.Default.Check, contentDescription = null, Modifier.size(14.dp)) })
                }
                IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error) }
            }
            if (project.description.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(project.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(8.dp))
            Text("${project.fileCount} ملف · آخر فتح: ${java.text.SimpleDateFormat("dd/MM HH:mm").format(project.lastOpenedAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
