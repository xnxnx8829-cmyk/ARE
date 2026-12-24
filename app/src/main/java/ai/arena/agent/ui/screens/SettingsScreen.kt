package ai.arena.agent.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import ai.arena.agent.data.*
import ai.arena.agent.ui.AppViewModel
import ai.arena.agent.ui.components.SectionHeader

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: AppViewModel) {
    val settings by vm.settings.collectAsState()
    var showKey by remember { mutableStateOf(false) }
    var modelMenu by remember { mutableStateOf(false) }
    var fishMenu by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SectionHeader(
            title = "الإعدادات",
            subtitle = "نفس هيئة إعدادات Claude Code: النموذج، المظهر، الأدوات، والأصوات.",
        )

        // Model
        Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("النموذج (عقل Arena AI)", fontWeight = FontWeight.Bold)
                ExposedDropdownMenuBox(expanded = modelMenu, onExpandedChange = { modelMenu = it }) {
                    OutlinedTextField(
                        value = settings.modelLabel,
                        onValueChange = {},
                        readOnly = true,
                        modifier = Modifier.fillMaxWidth().menuAnchor(),
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = modelMenu) },
                    )
                    ExposedDropdownMenu(expanded = modelMenu, onDismissRequest = { modelMenu = false }) {
                        ARENA_MODELS.forEach { (id, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    vm.updateSettings { it.copy(model = id) }
                                    modelMenu = false
                                },
                            )
                        }
                    }
                }
            }
        }

        // Appearance
        Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("المظهر واللغة", fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("الوضع الليلي", Modifier.weight(1f))
                    Switch(checked = settings.themeMode != "light", onCheckedChange = { on ->
                        vm.updateSettings { it.copy(themeMode = if (on) "dark" else "light") }
                    })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("اللغة: العربية / English", Modifier.weight(1f))
                    Switch(checked = settings.language == "en", onCheckedChange = { on ->
                        vm.updateSettings { it.copy(language = if (on) "en" else "ar") }
                    })
                }
            }
        }

        // Arena AI API (OpenAI-compatible)
        val apiTestStatus by vm.apiTestStatus.collectAsState()
        Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Build, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Arena AI API — العقل الحقيقي", fontWeight = FontWeight.Bold)
                }
                Text(
                    if (settings.hasArenaApi) "✅ مفعّلة — المحادثة تذهب إلى Arena API مع بثّ وأدوات."
                    else "بدون مفتاح يستخدم التطبيق المحرك المحلي. أدخل Base URL ومفتاح API لربط عقل Arena الحقيقي (يعمل أيضاً مع Ollama: http://<IP>:11434/v1).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (settings.hasArenaApi) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = settings.arenaBaseUrl,
                    onValueChange = { newUrl -> vm.updateSettings { s -> s.copy(arenaBaseUrl = newUrl) } },
                    label = { Text("Base URL (OpenAI-compatible)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = settings.arenaApiKey,
                    onValueChange = { newKey -> vm.updateSettings { s -> s.copy(arenaApiKey = newKey) } },
                    label = { Text("Arena API Key") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("استخدام Arena API", Modifier.weight(1f))
                    Switch(
                        checked = settings.useArenaApi,
                        onCheckedChange = { on -> vm.updateSettings { s -> s.copy(useArenaApi = on) } },
                    )
                }
                Button(onClick = vm::testApiConnection, modifier = Modifier.fillMaxWidth()) {
                    Text("اختبار الاتصال")
                }
                if (apiTestStatus.isNotBlank()) {
                    Text(apiTestStatus, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        // Fish Audio
        Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Phone, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(8.dp))
                    Text("Fish Audio — أصوات حقيقية", fontWeight = FontWeight.Bold)
                }
                Text(
                    if (settings.hasFishKey) "✅ مفتاح API محفوظ — ستعمل أصوات S3 Pro / S2."
                    else "لم تُضف مفتاحاً بعد. احصل على مفتاح مجاني من fish.audio ثم ألصقه هنا.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (settings.hasFishKey) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = settings.fishApiKey,
                    onValueChange = { newKey -> vm.updateSettings { s -> s.copy(fishApiKey = newKey) } },
                    label = { Text("Fish API Key") },
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(if (showKey) Icons.Default.Lock else Icons.Default.Search, contentDescription = null)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                ExposedDropdownMenuBox(expanded = fishMenu, onExpandedChange = { fishMenu = it }) {
                    OutlinedTextField(
                        value = settings.fishModel,
                        onValueChange = {},
                        readOnly = true,
                        modifier = Modifier.fillMaxWidth().menuAnchor(),
                        label = { Text("نموذج الصوت") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = fishMenu) },
                    )
                    ExposedDropdownMenu(expanded = fishMenu, onDismissRequest = { fishMenu = false }) {
                        FISH_MODELS.forEach { (id, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    vm.updateSettings { it.copy(fishModel = id) }
                                    fishMenu = false
                                },
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("محرك الصوت المفضّل", Modifier.weight(1f))
                    FilterChip(
                        selected = settings.voiceEngine == "auto",
                        onClick = { vm.updateSettings { it.copy(voiceEngine = "auto") } },
                        label = { Text("تلقائي") },
                    )
                    Spacer(Modifier.width(6.dp))
                    FilterChip(
                        selected = settings.voiceEngine == "device",
                        onClick = { vm.updateSettings { it.copy(voiceEngine = "device") } },
                        label = { Text("جهاز فقط") },
                    )
                }
            }
        }

        // Agent behaviour
        Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("سلوك الوكيل", fontWeight = FontWeight.Bold)
                SettingsSwitchRow("إظهار التفكير (Thinking)", settings.showThinking) { on -> vm.updateSettings { s -> s.copy(showThinking = on) } }
                SettingsSwitchRow("السماح باستخدام الأدوات (Read / Write / Bash)", settings.allowToolUse) { on -> vm.updateSettings { s -> s.copy(allowToolUse = on) } }
                SettingsSwitchRow("نطق الردود تلقائياً", settings.autoSpeakReplies) { on -> vm.updateSettings { s -> s.copy(autoSpeakReplies = on) } }
                SettingsSwitchRow("البث التدفقي للردود", settings.streaming) { on -> vm.updateSettings { s -> s.copy(streaming = on) } }
                SettingsSwitchRow("الإشعارات", settings.notifications) { on -> vm.updateSettings { s -> s.copy(notifications = on) } }
            }
        }

        // About / credits
        Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("حول Arena AI Agent", fontWeight = FontWeight.Bold)
                Text(
                    "الإصدار 1.0.0 — وكيل برمجة على هيئة Claude Code، بعقل Arena AI.\n\n" +
                    "مصادر مفتوحة استُلهِم منها:\n" +
                    "• Fish Audio: fish-speech · fish-audio-python · fish-realtime\n" +
                    "• مكتبات المهارات: claude-skills · claude-skills-library\n" +
                    "• المحادثة الصوتية: voice-chat-ai · dograh · GitHub topics/voice-ai\n\n" +
                    "كل المهارات والأصوات في هذا التطبيق أصلية ومكتوبة خصيصاً لخدمة Arena AI.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(onClick = vm::clearHistory, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Delete, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("مسح سجل المحادثة")
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}


@Composable
private fun SettingsSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
