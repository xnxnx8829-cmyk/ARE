package ai.arena.agent.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ai.arena.agent.data.VoiceOption
import ai.arena.agent.engine.AgentEngine
import ai.arena.agent.ui.AppViewModel
import ai.arena.agent.ui.components.SectionHeader
import ai.arena.agent.voice.VoiceService
import androidx.core.content.ContextCompat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceScreen(vm: AppViewModel) {
    var tab by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        SectionHeader(
            title = "الأصوات الحقيقية",
            subtitle = "Fish Audio (S3 Pro / S2) لأصوات استوديو واقعية + أصوات الجهاز تعمل فوراً دون مفتاح.",
        )
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("ستوديو الأصوات") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("محادثة صوتية حية") })
        }
        when (tab) {
            0 -> VoiceStudio(vm)
            else -> LiveVoiceChat(vm)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VoiceStudio(vm: AppViewModel) {
    val settings by vm.settings.collectAsState()
    val status by vm.voiceStatus.collectAsState()
    var text by remember {
        mutableStateOf("مرحباً! أنا Arena AI Agent — وكيل برمجة بمكتبة مهارات كاملة وأصوات حقيقية. ما الذي سنبنيه اليوم؟")
    }
    var selectedId by remember { mutableStateOf(settings.selectedVoiceId) }

    val selectedVoice = vm.voices.firstOrNull { it.id == selectedId } ?: vm.voices.first()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("النص المراد نطقه") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                shape = RoundedCornerShape(16.dp),
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { if (text.isNotBlank()) vm.speak(text, selectedVoice) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("استمع الآن")
                }
                OutlinedButton(onClick = vm::stopVoice) {
                    Icon(Icons.Default.Close, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("إيقاف")
                }
            }
        }
        item {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(12.dp)) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(8.dp))
                    Text(status, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        item {
            Column {
                Text("السرعة: ${settings.ttsRate}", fontWeight = FontWeight.SemiBold)
                Slider(
                    value = settings.ttsRate,
                    onValueChange = { newRate -> vm.updateSettings { s -> s.copy(ttsRate = newRate) } },
                    valueRange = 0.5f..2.0f,
                )
            }
        }
        item {
            Column {
                Text("النبرة: ${settings.ttsPitch}", fontWeight = FontWeight.SemiBold)
                Slider(
                    value = settings.ttsPitch,
                    onValueChange = { newPitch -> vm.updateSettings { s -> s.copy(ttsPitch = newPitch) } },
                    valueRange = 0.5f..2.0f,
                )
            }
        }
        item {
            Text("اختر صوتاً حقيقياً", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        }
        items(vm.voices) { voice ->
            VoiceCard(
                voice = voice,
                selected = voice.id == selectedId,
                hasFishKey = settings.hasFishKey,
                onSelect = {
                    selectedId = voice.id
                    vm.updateSettings { it.copy(selectedVoiceId = voice.id) }
                },
                onPreview = { if (text.isNotBlank()) vm.speak(text, voice) },
            )
        }
        item {
            Text(
                "Fish Audio: أضف مفتاح API من الإعدادات (fish.audio) لتفعيل أصوات S3 Pro / S2 الواقعية، مع استنساخ صوتي بأي reference_id تملكه. بدون مفتاح، تُستخدم أصوات الجهاز تلقائياً.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun VoiceCard(
    voice: VoiceOption,
    selected: Boolean,
    hasFishKey: Boolean,
    onSelect: () -> Unit,
    onPreview: () -> Unit,
) {
    Card(
        onClick = onSelect,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        ),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                color = if (voice.engine == "fish") MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
                shape = CircleShape,
                modifier = Modifier.size(44.dp),
            ) {
                Icon(Icons.Default.Phone, contentDescription = null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.padding(11.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(voice.name, fontWeight = FontWeight.Bold)
                Text(
                    "${voice.language} · ${if (voice.engine == "fish") "Fish Audio" else "صوت جهاز"} · ${voice.style}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(voice.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (voice.engine == "fish" && !hasFishKey) {
                    Text("⚠️ يحتاج مفتاح Fish Audio من الإعدادات", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
            IconButton(onClick = onPreview) {
                Icon(Icons.Default.PlayArrow, contentDescription = "معاينة")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LiveVoiceChat(vm: AppViewModel) {
    val settings by vm.settings.collectAsState()
    val status by vm.voiceStatus.collectAsState()
    val context = LocalContext.current
    var listening by remember { mutableStateOf(false) }
    var heard by remember { mutableStateOf("") }
    var reply by remember { mutableStateOf("") }
    var speaking by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) vm.setVoiceStatus("الميكروفون جاهز — اضغط الزر وتحدث")
        else vm.setVoiceStatus("⚠️ يلزم إذن الميكروفون للتحدث مع Arena AI")
    }

    val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED

    fun listen() {
        if (!hasMic) {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        vm.stopVoice()
        listening = true
        vm.setVoiceStatus("🎧 أستمع إليك…")
        vm.voiceService.startListening(VoiceService.defaultLocale(settings.language), object : VoiceService.ListenListener {
            override fun onPartial(text: String) { heard = text }
            override fun onFinal(text: String) {
                listening = false
                heard = text
                val ar = text.any { it in '؀'..'ۿ' }
                val spoken = AgentEngine.spokenReply(text, ar)
                reply = spoken
                speaking = true
                vm.speak(spoken)
                vm.setVoiceStatus("💬 Arena AI يجيبك…")
            }
            override fun onError(message: String) {
                listening = false
                vm.setVoiceStatus("⚠️ $message")
            }
            override fun onEnd() { listening = false }
        })
    }

    Column(
        Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            color = if (listening) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
            shape = CircleShape,
            modifier = Modifier.size(150.dp),
        ) {
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    if (listening) Icons.Default.Phone else Icons.Default.Phone,
                    contentDescription = null,
                    Modifier.size(52.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(if (listening) "أستمع…" else "تحدث", fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = {
                if (listening) { vm.voiceService.stopListening(); listening = false } else listen()
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(if (listening) Icons.Default.Close else Icons.Default.Phone, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(if (listening) "إيقاف الاستماع" else "اضغط للتحدث مع Arena AI")
        }
        Spacer(Modifier.height(16.dp))
        Text(status, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(16.dp))
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.padding(14.dp)) {
                Text("سمعتك:", fontWeight = FontWeight.Bold)
                Text(heard.ifBlank { "—" }, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(10.dp))
                Text("ردّ Arena AI:", fontWeight = FontWeight.Bold)
                Text(reply.ifBlank { "—" }, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "المحادثة: ميكروفون ← تعرف على الصوت ← عقل Arena AI ← نطق (Fish Audio أو صوت الجهاز).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
