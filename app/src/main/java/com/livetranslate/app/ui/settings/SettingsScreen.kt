package com.livetranslate.app.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.util.UUID
import com.livetranslate.app.data.UserSettings

private val BgVoid = Color(0xFF07090F)
private val BgCard = Color(0xFF0F1420)
private val BgInput = Color(0xFF0A0E17)
private val BorderDim = Color(0xFF1E293B)
private val NeonCyan = Color(0xFF00F0FF)
private val NeonViolet = Color(0xFFA855F7)
private val NeonEmerald = Color(0xFF10B981)
private val NeonAmber = Color(0xFFF59E0B)
private val NeonCrimson = Color(0xFFFF3B5C)
private val TxtMain = Color(0xFFF8FAFC)
private val TxtSub = Color(0xFF94A3B8)

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel,
    onOpenOverlayPermission: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf(NeonProfileStore.load(context)) }
    var selectedTab by remember { mutableStateOf(0) }
    var testingId by remember { mutableStateOf<String?>(null) }
    var asrEditing by remember { mutableStateOf(!NeonProfileStore.isSaved(context)) }
    var editingProfile by remember { mutableStateOf<NeonAiProfile?>(null) }
    var showResetPromptDialog by remember { mutableStateOf(false) }
    var showImportJsonDialog by remember { mutableStateOf(false) }
    var importJsonInput by remember { mutableStateOf("") }

    fun persist(newState: NeonConfigState) {
        val old = state
        state = newState
        // ส่งเฉพาะค่าจอที่เปลี่ยน ไปยังค่าที่ overlay ใช้จริง
        val app = context.applicationContext as com.livetranslate.app.LiveTranslateApp
        scope.launch {
            app.settingsRepository.update { s ->
                s.copy(
                    fontSizeSp = if (old.fontSizeSp != newState.fontSizeSp) newState.fontSizeSp else s.fontSizeSp,
                    backgroundAlpha = if (old.bgOpacity != newState.bgOpacity) newState.bgOpacity else s.backgroundAlpha,
                    bilingual = if (old.showOriginalLine != newState.showOriginalLine) newState.showOriginalLine else s.bilingual,
                    overlayAutoHideMs = if (old.autoHideSeconds != newState.autoHideSeconds) newState.autoHideSeconds * 1000L else s.overlayAutoHideMs,
                    translationSystemMemory = if (old.systemMemory != newState.systemMemory) newState.systemMemory else s.translationSystemMemory,
                    translationSystemPrompt = if (old.customPrompt != newState.customPrompt) newState.customPrompt else s.translationSystemPrompt,
                )
            }
        }
        NeonProfileStore.save(context, newState.copy(useStudioPipeline = true))
    }

    val exportFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val json = NeonProfileStore.toJson(state, includeKeys = true)
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            }.onSuccess {
                Toast.makeText(context, "✅ เซฟไฟล์ Backup (Key + Prompt) แล้ว", Toast.LENGTH_LONG).show()
            }.onFailure {
                Toast.makeText(context, "❌ เซฟไฟล์ไม่สำเร็จ", Toast.LENGTH_LONG).show()
            }
        }
    }
    val importFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                NeonProfileStore.fromJson(raw)
            }.onSuccess {
                persist(it)
                Toast.makeText(context, "✅ กู้คืน Key + Prompt จากไฟล์แล้ว!", Toast.LENGTH_LONG).show()
            }.onFailure {
                Toast.makeText(context, "❌ ไฟล์ Backup ไม่ถูกต้อง", Toast.LENGTH_LONG).show()
            }
        }
    }

    val primaryProfile = state.profiles.firstOrNull { it.id == state.primaryProfileId } ?: state.profiles.firstOrNull()
    val fallbackProfile = state.profiles.firstOrNull { it.id == state.fallbackProfileId && it.id != state.primaryProfileId }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgVoid)
            .statusBarsPadding()
    ) {
        // ==================== TOP NEON HEADER ====================
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF0B1120), Color(0xFF130F26), Color(0xFF0B1120))
                    )
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "LiveSub",
                        color = TxtMain,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Brush.horizontalGradient(listOf(NeonCyan, NeonViolet)))
                            .padding(horizontal = 10.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "GemiNi-Neon",
                            color = Color(0xFF041016),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                val asrLabel = when (state.asrMode) {
                    "sensevoice_cloud" -> "SenseVoice Cloud"
                    "sensevoice_local" -> "SenseVoice Local"
                    else -> "Groq Whisper"
                }
                Text(
                    text = "🎙️ $asrLabel  ➔  ⚡ ${primaryProfile?.model ?: "-"}  ➔  🇹🇭 ไทย",
                    color = NeonCyan.copy(alpha = 0.9f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Box(Modifier.fillMaxWidth().height(1.dp).background(NeonCyan.copy(alpha = 0.25f)))

        // Provider mode is independent from each provider's saved configuration.
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("pipeline" to "Pipeline", "direct_gemini" to "Direct Gemini", "custom" to "Custom Provider").forEach { (id, label) ->
                val active = state.providerMode == id
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) NeonViolet.copy(alpha = 0.2f) else BgCard,
                    border = BorderStroke(1.dp, if (active) NeonViolet else BorderDim),
                    modifier = Modifier.clickable {
                        val next = when (id) {
                            "pipeline" -> state.copy(providerMode = id, asrMode = "sensevoice_cloud", primaryProfileId = state.pipelinePrimaryProfileId)
                            "direct_gemini" -> state.copy(providerMode = id, asrMode = "gemini_direct", primaryProfileId = state.directGeminiProfileId)
                            else -> {
                                val custom = state.profiles.firstOrNull { it.type == "custom" }
                                    ?: NeonAiProfile(
                                        id = "custom-${UUID.randomUUID().toString().take(8)}",
                                        name = "Custom Provider", type = "custom",
                                        baseUrl = "", model = "", apiKey = ""
                                    )
                                state.copy(
                                    providerMode = id,
                                    asrMode = "sensevoice_cloud",
                                    profiles = if (state.profiles.any { it.id == custom.id }) state.profiles else state.profiles + custom,
                                    primaryProfileId = custom.id,
                                    customPrimaryProfileId = custom.id
                                )
                            }
                        }
                        persist(next)
                        selectedTab = if (id == "pipeline") 0 else 1
                    }
                ) {
                    Text(label, color = if (active) NeonViolet else TxtSub, fontSize = 12.sp,
                        fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp))
                }
            }
        }

        // ==================== 4 NEON TABS ====================
        val tabs = listOf("🎙️ ASR", "🤖 AI แปล", "📝 Prompt", "🎨 จอ & สำรอง")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tabs.forEachIndexed { idx, label ->
                val active = selectedTab == idx
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) NeonCyan.copy(alpha = 0.16f) else BgCard,
                    border = BorderStroke(1.dp, if (active) NeonCyan else BorderDim),
                    modifier = Modifier.clickable { selectedTab = idx }
                ) {
                    Text(
                        text = label,
                        color = if (active) NeonCyan else TxtSub,
                        fontSize = 13.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
            }
        }

        // ==================== TAB CONTENT ====================
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                // ---------------- TAB 0: ASR (SenseVoice ช่องแรก) ----------------
                0 -> {
                    NeonSectionCard(
                        title = "🔇 ตัดเสียงหลอนและช่วงเงียบ",
                        subtitle = "มีผลตอนเริ่มแปลรอบใหม่"
                    ) {
                        @Composable
                        fun Option(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(label, color = TxtMain, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                Switch(checked = checked, onCheckedChange = onChange)
                            }
                        }

                        Option("ตัดคำหลอนของ ASR", state.filterHallucination) {
                            persist(state.copy(filterHallucination = it))
                        }
                        Option("ข้ามช่วงเงียบ", state.skipSilence) {
                            persist(state.copy(skipSilence = it))
                        }
                        if (state.skipSilence) {
                            Text(
                                "ระดับตัดเสียงเบา: ${"%.3f".format(state.silenceThreshold)} (สูง = ตัดมากขึ้น)",
                                color = TxtSub, fontSize = 12.sp
                            )
                            Slider(
                                value = state.silenceThreshold,
                                onValueChange = { persist(state.copy(silenceThreshold = it)) },
                                valueRange = 0.003f..0.03f
                            )
                        }
                    }

                    NeonSectionCard(
                        title = "1. 🎙️ ช่องแรก — ถอดเสียง (ASR)",
                        subtitle = "เลือกโหมดถอดเสียงหลัก แยกออกจากตัวแปลภาษาชัดเจน"
                    ) {
                        val modes = listOf(
                            "sensevoice_cloud" to "☁️ SenseVoice Cloud (แนะนำ)",
                            "groq_whisper" to "⚡ Groq Whisper",
                        "gemini_direct" to "✨ Gemini ฟังเสียงแปลตรง"
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            modes.forEach { (id, title) ->
                                val selected = state.asrMode == id
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) NeonEmerald.copy(alpha = 0.18f) else BgInput,
                                    border = BorderStroke(1.dp, if (selected) NeonEmerald else BorderDim),
                                    modifier = Modifier.clickable { persist(state.copy(asrMode = id)) }
                                ) {
                                    Text(
                                        text = title,
                                        color = if (selected) NeonEmerald else TxtSub,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }

                        if (state.asrMode == "sensevoice_cloud") {
                            Spacer(Modifier.height(12.dp))
                            var urlInput by remember(state.senseVoiceUrl) { mutableStateOf(state.senseVoiceUrl) }
                            var keyInput by remember(state.senseVoiceKey) { mutableStateOf(state.senseVoiceKey) }
                            var modelInput by remember(state.senseVoiceModel) { mutableStateOf(state.senseVoiceModel) }
                            var showAsrKey by remember { mutableStateOf(false) }

                            NeonInputLabel("🌐 Sensvoice Endpoint URL")
                            OutlinedTextField(colors = neonFieldColors(), 
                                value = urlInput,
                                onValueChange = { urlInput = it },
                                singleLine = true,
                                enabled = asrEditing,
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("https://your-sensevoice-server/v1/audio/transcriptions", color = TxtSub, fontSize = 12.sp) }
                            )
                            Spacer(Modifier.height(8.dp))
                            MultiApiKeyField(
                                label = "🔑 SenseVoice API Key",
                                value = keyInput,
                                onValueChange = { keyInput = it },
                                placeholder = "Sensvoice Key",
                                enabled = asrEditing,
                            )
                            Spacer(Modifier.height(8.dp))
                            NeonInputLabel("การยืนยันตัวตนของโฮสต์")
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("none" to "None", "bearer" to "Bearer", "custom" to "Custom Header").forEach { (mode, label) ->
                                    val active = state.senseVoiceAuthMode == mode
                                    OutlinedButton(
                                        onClick = { persist(state.copy(senseVoiceAuthMode = mode)) },
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                                        border = BorderStroke(1.dp, if (active) NeonCyan else BorderDim)
                                    ) { Text(label, fontSize = 10.sp, color = if (active) NeonCyan else TxtSub) }
                                }
                            }
                            if (state.senseVoiceAuthMode == "custom") {
                                OutlinedTextField(colors = neonFieldColors(), value = state.senseVoiceHeaderName,
                                    onValueChange = { persist(state.copy(senseVoiceHeaderName = it)) },
                                    singleLine = true, modifier = Modifier.fillMaxWidth(), label = { Text("Header name") })
                                OutlinedTextField(colors = neonFieldColors(), value = state.senseVoiceHeaderValue,
                                    onValueChange = { persist(state.copy(senseVoiceHeaderValue = it)) },
                                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                                    visualTransformation = PasswordVisualTransformation(), label = { Text("Header value") })
                            }
                            Spacer(Modifier.height(8.dp))
                            NeonInputLabel("🤖 SenseVoice Model")
                            OutlinedTextField(colors = neonFieldColors(), 
                                value = modelInput,
                                onValueChange = { modelInput = it },
                                singleLine = true,
                                enabled = asrEditing,
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("sensevoice", color = TxtSub) }
                            )

                            Spacer(Modifier.height(10.dp))
                            StatusPill(state.asrStatus, state.asrStatusMsg)
                            Spacer(Modifier.height(10.dp))

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { asrEditing = true }, modifier = Modifier.weight(0.7f)) { Text("แก้ไข", color = TxtMain) }
                                OutlinedButton(
                                    onClick = {
                                        persist(state.copy(
                                            senseVoiceUrl = urlInput.trim(),
                                            senseVoiceKey = keyInput.trim(),
                                            senseVoiceModel = modelInput.trim().ifEmpty { "Sensvoice" }
                                        ))
                                        asrEditing = false
                                        Toast.makeText(context, "บันทึก SenseVoice แล้ว", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.weight(1f),
                                    border = BorderStroke(1.dp, NeonEmerald)
                                ) { Text("บันทึก", color = NeonEmerald, fontWeight = FontWeight.Bold) }
                                OutlinedButton(
                                    onClick = {
                                        testingId = "asr"
                                        scope.launch {
                                            val (ok, msg) = NeonProfileStore.testSenseVoiceHealth(
                                                urlInput.trim(), keyInput.trim(), state.senseVoiceAuthMode,
                                                state.senseVoiceHeaderName, state.senseVoiceHeaderValue
                                            )
                                            persist(state.copy(asrStatus = if (ok) "OK" else "ERROR", asrStatusMsg = msg))
                                            testingId = null
                                        }
                                    },
                                    enabled = testingId == null,
                                    modifier = Modifier.weight(1f),
                                    border = BorderStroke(1.dp, NeonCyan)
                                ) { Text(if (testingId == "asr") "กำลังทดสอบ" else "ทดสอบ", color = NeonCyan) }
                            }
                        } else if (state.asrMode == "sensevoice_local") {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "✅ โหมดออฟไลน์บนเครื่อง — ไม่ต้องใช้ API Key และไม่กินเน็ต",
                                color = NeonEmerald,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "⚡ โหมด Groq Whisper จะใช้ Groq API Key จากโปรไฟล์ในแท็บ '🤖 AI แปล' อัตโนมัติ",
                                color = NeonAmber,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                // ---------------- TAB 1: AI แปล (Groq Qwen 3.8 + Fallback) ----------------
                1 -> {
                    NeonSectionCard(
                        title = "2. 🤖 โปรไฟล์ AI แปลภาษา (Single Source of Truth)",
                        subtitle = "ตั้งค่าตัวหลัก (Primary) และตัวสำรอง (Fallback) แยกคีย์ขาดจากกันไม่ตีกัน"
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PipelineBadge("ตัวหลัก", primaryProfile?.name ?: "-", NeonCyan, Modifier.weight(1f))
                            PipelineBadge("ตัวสำรอง", fallbackProfile?.name ?: "ปิดใช้งาน", NeonViolet, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))

                        state.profiles.forEach { profile ->
                            val isPrimary = profile.id == state.primaryProfileId
                            val isFallback = profile.id == state.fallbackProfileId && !isPrimary
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = BgInput,
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        isPrimary -> NeonCyan.copy(alpha = 0.7f)
                                        isFallback -> NeonViolet.copy(alpha = 0.7f)
                                        else -> BorderDim
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clickable { editingProfile = profile }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = profile.name,
                                            color = TxtMain,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (isPrimary) {
                                            RoleChip("ตัวหลัก", NeonCyan)
                                        } else if (isFallback) {
                                            RoleChip("สำรอง", NeonViolet)
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Model: ${profile.model.ifBlank { "(ยังไม่ระบุ)" }}  •  Key: ${ApiErrorMapper.maskKey(profile.apiKey)}",
                                        color = TxtSub,
                                        fontSize = 12.sp
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        StatusPill(profile.status, profile.statusMessage)
                                        Text("แตะเพื่อตั้งค่า ➔", color = NeonCyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                val newP = NeonAiProfile(
                                    id = "custom_" + UUID.randomUUID().toString().take(6),
                                    name = "🛠️ Custom OpenAI-Compatible",
                                    type = "custom",
                                    baseUrl = "https://",
                                    model = "",
                                    apiKey = ""
                                )
                                persist(state.copy(profiles = state.profiles + newP))
                                editingProfile = newP
                            },
                            border = BorderStroke(1.dp, NeonViolet),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = NeonViolet)
                            Spacer(Modifier.width(6.dp))
                            Text("เพิ่ม Custom Provider ใหม่", color = NeonViolet, fontWeight = FontWeight.Bold)
                        }
                    }

                    NeonSectionCard(
                        title = "⚡ ทดสอบแปลสด (Primary + Fallback)",
                        subtitle = "ยิงแปลประโยคจริงผ่าน Groq Qwen 3.8 (สลับ Fallback อัตโนมัติถ้าติด Limit)"
                    ) {
                        var sampleText by remember { mutableStateOf("すごい！この翻訳アプリは本当に速いですね。") }
                        var liveResult by remember { mutableStateOf("") }
                        var liveMeta by remember { mutableStateOf("") }
                        var isRunningLive by remember { mutableStateOf(false) }

                        OutlinedTextField(colors = neonFieldColors(), 
                            value = sampleText,
                            onValueChange = { sampleText = it },
                            minLines = 2,
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                isRunningLive = true
                                liveResult = ""
                                liveMeta = "กำลังยิงแปล..."
                                scope.launch {
                                    runCatching {
                                        NeonLivePipelineClient.translateWithFallback(context, sampleText)
                                    }.onSuccess { res ->
                                        liveResult = res.translatedText
                                        liveMeta = "✅ \${res.providerName} • \${res.latencyMs} ms" +
                                            if (res.didFallback) " (สลับ Fallback อัตโนมัติ)" else ""
                                    }.onFailure { err ->
                                        liveResult = ""
                                        liveMeta = "❌ แปลไม่สำเร็จ — ตรวจสอบ API Key หรือ Model ID"
                                    }
                                    isRunningLive = false
                                }
                            },
                            enabled = !isRunningLive,
                            colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = Color(0xFF041016)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isRunningLive) "กำลังแปล..." else "🚀 ยิงทดสอบแปลเป็นภาษาไทย", fontWeight = FontWeight.Bold)
                        }
                        if (liveMeta.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text(liveMeta, color = if (liveMeta.startsWith("✅")) NeonEmerald else NeonCrimson, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        if (liveResult.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = BgInput,
                                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = liveResult,
                                    color = TxtMain,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }

                // ---------------- TAB 2: ภาษา + Prompt & System Memory ----------------
                2 -> {
                    NeonSectionCard(
                        title = "3. 🌐 ภาษาต้นทาง ➔ ภาษาไทย",
                        subtitle = "บังคับผลลัพธ์เป็นภาษาไทยเสมอแม้สลับไปใช้ตัวสำรอง"
                    ) {
                        val langs = listOf("auto" to "Auto Detect", "ja" to "ญี่ปุ่น (JP)", "zh" to "จีน (CN)", "en" to "อังกฤษ (EN)", "ko" to "เกาหลี (KO)")
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            langs.forEach { (code, label) ->
                                val active = state.sourceLanguage == code
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) NeonCyan.copy(alpha = 0.16f) else BgInput,
                                    border = BorderStroke(1.dp, if (active) NeonCyan else BorderDim),
                                    modifier = Modifier.clickable { persist(state.copy(sourceLanguage = code)) }
                                ) {
                                    Text(
                                        text = label,
                                        color = if (active) NeonCyan else TxtSub,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }

                    NeonSectionCard(
                        title = "📝 Prompt Lab & System Memory",
                        subtitle = "แยกคลังคำศัพท์ประจำเรื่องกับคำสั่งสไตล์การแปลชัดเจน"
                    ) {
                        var memInput by remember(state.systemMemory) { mutableStateOf(state.systemMemory) }
                        var promptInput by remember(state.customPrompt) { mutableStateOf(state.customPrompt) }

                        NeonInputLabel("🧠 System Memory (ชื่อตัวละคร / สรรพนาม / บริบท)")
                        OutlinedTextField(colors = neonFieldColors(), 
                            value = memInput,
                            onValueChange = { memInput = it },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("เช่น ใช้ภาษาพูดเป็นธรรมชาติ สรรพนาม ฉัน/นาย", color = TxtSub, fontSize = 12.sp) }
                        )
                        Spacer(Modifier.height(10.dp))
                        NeonInputLabel("🎯 Custom Prompt (คำสั่งแปลซับ)")
                        OutlinedTextField(colors = neonFieldColors(), 
                            value = promptInput,
                            onValueChange = { promptInput = it },
                            minLines = 4,
                            maxLines = 6,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    persist(state.copy(systemMemory = memInput.trim(), customPrompt = promptInput.trim()))
                                    Toast.makeText(context, "✅ บันทึก Prompt และ Memory แล้ว", Toast.LENGTH_SHORT).show()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = Color(0xFF041016)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1.3f)
                            ) {
                                Text("💾 บันทึก Prompt", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { showResetPromptDialog = true },
                                border = BorderStroke(1.dp, NeonCrimson),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(0.9f)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = NeonCrimson, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("รีเซ็ต", color = NeonCrimson, fontSize = 12.sp)
                            }
                        }
                    }
                }

                // ---------------- TAB 3: Overlay & Backup/Diagnostics ----------------
                3 -> {
                    NeonSectionCard(
                        title = "4. 🎨 ตัวอย่างและตั้งค่า Overlay ซับสด",
                        subtitle = "ปรับขนาดฟอนต์ ความทึบพื้นหลัง และเวลาซ่อนอัตโนมัติ"
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black.copy(alpha = state.bgOpacity))
                                .padding(14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                if (state.showOriginalLine) {
                                    Text("すごい！本当に速いですね", color = TxtSub, fontSize = (state.fontSizeSp * 0.72f).sp)
                                }
                                Text(
                                    "สุดยอดเลย! แปลไวมากจริงๆ",
                                    color = TxtMain,
                                    fontSize = state.fontSizeSp.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("ขนาดตัวอักษร: ${state.fontSizeSp.toInt()} sp", color = TxtMain, fontSize = 13.sp)
                        Slider(
                            value = state.fontSizeSp,
                            onValueChange = { persist(state.copy(fontSizeSp = it)) },
                            valueRange = 12f..32f,
                            colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = NeonCyan)
                        )
                        Text("ความทึบพื้นหลัง: ${(state.bgOpacity * 100).toInt()}%", color = TxtMain, fontSize = 13.sp)
                        Slider(
                            value = state.bgOpacity,
                            onValueChange = { persist(state.copy(bgOpacity = it)) },
                            valueRange = 0.1f..0.95f,
                            colors = SliderDefaults.colors(thumbColor = NeonViolet, activeTrackColor = NeonViolet)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("แสดงบรรทัดภาษาต้นฉบับคู่กับภาษาไทย", color = TxtMain, fontSize = 13.sp)
                            Switch(
                                checked = state.showOriginalLine,
                                onCheckedChange = { persist(state.copy(showOriginalLine = it)) }
                            )
                        }
                    }

                    NeonSectionCard(
                        title = "💾 สำรอง / กู้คืนการตั้งค่า (JSON)",
                        subtitle = "คัดลอกหรือวาง JSON เพื่อย้ายโปรไฟล์ (ซ่อน Key ใน Log เสมอ)"
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val json = NeonProfileStore.toJson(state, includeKeys = true)
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("LiveSub_Config", json))
                                    Toast.makeText(context, "✅ คัดลอก Config พร้อม API Key ทั้งหมดลงคลิปบอร์ดแล้ว", Toast.LENGTH_LONG).show()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color(0xFF041016)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("📋 คัดลอก JSON", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    importJsonInput = ""
                                    showImportJsonDialog = true
                                },
                                border = BorderStroke(1.dp, NeonViolet),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("📥 นำเข้า JSON", color = NeonViolet, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { exportFileLauncher.launch("livesub_backup.json") },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = Color(0xFF041016)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("💾 เซฟไฟล์ Key+Prompt", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                            OutlinedButton(
                                onClick = { importFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                                border = BorderStroke(1.dp, NeonEmerald),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("📂 โหลดจากไฟล์", color = NeonEmerald, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    // ==================== DIALOG: แก้ไขโปรไฟล์ AI ====================
    editingProfile?.let { prof ->
        var name by remember(prof.id) { mutableStateOf(prof.name) }
        var baseUrl by remember(prof.id) { mutableStateOf(prof.baseUrl) }
        var model by remember(prof.id) { mutableStateOf(prof.model) }
        var apiKey by remember(prof.id) { mutableStateOf(prof.apiKey) }
        var showKey by remember(prof.id) { mutableStateOf(false) }
        var setAsPrimary by remember(prof.id) { mutableStateOf(prof.id == state.primaryProfileId) }
        var setAsFallback by remember(prof.id) { mutableStateOf(prof.id == state.fallbackProfileId) }
        var localStatus by remember(prof.id) { mutableStateOf(prof.status to prof.statusMessage) }

        AlertDialog(
            onDismissRequest = { editingProfile = null },
            containerColor = BgCard,
            title = { Text("ตั้งค่าโปรไฟล์ AI", color = TxtMain, fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeonInputLabel("ชื่อโปรไฟล์")
                    OutlinedTextField(colors = neonFieldColors(), value = name, onValueChange = { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth())

                    if (!prof.type.equals("gemini", ignoreCase = true)) {
                        NeonInputLabel("Base URL")
                        OutlinedTextField(colors = neonFieldColors(), value = baseUrl, onValueChange = { baseUrl = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }

                    NeonInputLabel("Model ID (เช่น qwen/qwen3.8-27b)")
                    OutlinedTextField(colors = neonFieldColors(), value = model, onValueChange = { model = it }, singleLine = true, modifier = Modifier.fillMaxWidth())

                    MultiApiKeyField(
                        label = "🔑 API Key",
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        placeholder = "API Key",
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = setAsPrimary, onCheckedChange = { setAsPrimary = it; if (it) setAsFallback = false })
                        Text("ตั้งเป็นตัวหลัก (Primary)", color = TxtMain, fontSize = 13.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = setAsFallback, onCheckedChange = { setAsFallback = it; if (it) setAsPrimary = false })
                        Text("ตั้งเป็นตัวสำรอง (Fallback)", color = TxtMain, fontSize = 13.sp)
                    }

                    StatusPill(localStatus.first, localStatus.second)
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = {
                            testingId = prof.id
                            scope.launch {
                                val candidate = prof.copy(
                                    name = name.trim().ifEmpty { prof.name },
                                    baseUrl = baseUrl.trim(), model = model.trim(), apiKey = apiKey.trim()
                                )
                                val (ok, msg) = NeonProfileStore.testAiProfile(candidate)
                                localStatus = (if (ok) "OK" else "ERROR") to msg
                                testingId = null
                            }
                        },
                        enabled = testingId == null
                    ) { Text(if (testingId == prof.id) "กำลังทดสอบ" else "ทดสอบ", color = NeonCyan) }
                    Button(
                        onClick = {
                            val updatedProf = prof.copy(
                                name = name.trim().ifEmpty { prof.name },
                                baseUrl = baseUrl.trim(), model = model.trim(), apiKey = apiKey.trim()
                            )
                            val newList = state.profiles.map { if (it.id == prof.id) updatedProf else it }
                            persist(state.copy(
                                profiles = newList,
                                primaryProfileId = if (setAsPrimary) prof.id else state.primaryProfileId,
                                pipelinePrimaryProfileId = if (setAsPrimary && state.providerMode == "pipeline") prof.id else state.pipelinePrimaryProfileId,
                                directGeminiProfileId = if (setAsPrimary && state.providerMode == "direct_gemini") prof.id else state.directGeminiProfileId,
                                customPrimaryProfileId = if (setAsPrimary && state.providerMode == "custom") prof.id else state.customPrimaryProfileId,
                                fallbackProfileId = if (setAsFallback) prof.id else state.fallbackProfileId
                            ))
                            editingProfile = null
                            Toast.makeText(context, "บันทึกโปรไฟล์แล้ว", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color(0xFF041016))
                    ) { Text("บันทึก", fontWeight = FontWeight.Bold) }
                }
            },
            dismissButton = {
                Row {
                    if (prof.type == "custom") {
                        TextButton(onClick = {
                            persist(state.copy(profiles = state.profiles.filterNot { it.id == prof.id }))
                            editingProfile = null
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = NeonCrimson, modifier = Modifier.size(16.dp))
                            Text("ลบ", color = NeonCrimson)
                        }
                    }
                    TextButton(onClick = { editingProfile = null }) {
                        Text("ปิด", color = TxtSub)
                    }
                }
            }
        )
    }

    // ==================== DIALOG: ยืนยันรีเซ็ต Prompt ====================
    if (showResetPromptDialog) {
        AlertDialog(
            onDismissRequest = { showResetPromptDialog = false },
            containerColor = BgCard,
            title = { Text("ยืนยันการรีเซ็ต Prompt?", color = TxtMain, fontWeight = FontWeight.Bold) },
            text = { Text("คำสั่ง Custom Prompt ปัจจุบันจะถูกแทนที่ด้วยค่าเริ่มต้นสำหรับ JP/CN ➔ ไทย", color = TxtSub) },
            confirmButton = {
                Button(
                    onClick = {
                        persist(state.copy(customPrompt = NeonConfigState.DEFAULT_PROMPT))
                        showResetPromptDialog = false
                        Toast.makeText(context, "รีเซ็ต Prompt เรียบร้อยแล้ว", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCrimson)
                ) { Text("ยืนยันรีเซ็ต") }
            },
            dismissButton = {
                TextButton(onClick = { showResetPromptDialog = false }) { Text("ยกเลิก", color = TxtSub) }
            }
        )
    }

    // ==================== DIALOG: นำเข้า JSON ====================
    if (showImportJsonDialog) {
        AlertDialog(
            onDismissRequest = { showImportJsonDialog = false },
            containerColor = BgCard,
            title = { Text("นำเข้าการตั้งค่า (JSON)", color = TxtMain, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(colors = neonFieldColors(), 
                    value = importJsonInput,
                    onValueChange = { importJsonInput = it },
                    minLines = 5,
                    maxLines = 8,
                    placeholder = { Text("วาง JSON ที่สำรองไว้ที่นี่...", color = TxtSub) },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        runCatching { NeonProfileStore.fromJson(importJsonInput) }
                            .onSuccess {
                                persist(it)
                                showImportJsonDialog = false
                                Toast.makeText(context, "✅ กู้คืนการตั้งค่าเรียบร้อย!", Toast.LENGTH_SHORT).show()
                            }
                            .onFailure {
                                Toast.makeText(context, "❌ รูปแบบ JSON ไม่ถูกต้อง", Toast.LENGTH_LONG).show()
                            }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = Color(0xFF041016))
                ) { Text("กู้คืนทันที", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showImportJsonDialog = false }) { Text("ยกเลิก", color = TxtSub) }
            }
        )
    }
}

@Composable
private fun NeonSectionCard(
    title: String,
    subtitle: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = BgCard,
        border = BorderStroke(1.dp, BorderDim),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, color = TxtMain, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = TxtSub, fontSize = 12.sp)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun NeonInputLabel(text: String) {
    Text(text, color = TxtSub, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 4.dp))
}

@Composable
private fun StatusPill(status: String, message: String) {
    val color = when (status) {
        "OK" -> NeonEmerald
        "ERROR" -> NeonCrimson
        else -> NeonAmber
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(message, color = color, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun RoleChip(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.18f))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(text, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PipelineBadge(role: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(role, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(value, color = TxtMain, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun neonFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = TxtMain, unfocusedTextColor = TxtMain,
    cursorColor = NeonCyan, focusedBorderColor = NeonCyan,
    unfocusedBorderColor = BorderDim,
    focusedContainerColor = BgInput, unfocusedContainerColor = BgInput
)

@Composable
private fun MultiApiKeyField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "วาง API Key ที่นี่",
    enabled: Boolean = true,
) {
    var slots by remember {
        mutableStateOf(
            value.split(",", "\n", ";").map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("") }
        )
    }
    var showKeys by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(value) {
        val cur = slots.map { it.trim() }.filter { it.isNotEmpty() }.joinToString(",")
        val inc = value.split(",", "\n", ";").map { it.trim() }.filter { it.isNotEmpty() }.joinToString(",")
        if (cur != inc) {
            slots = value.split(",", "\n", ";").map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("") }
        }
    }

    fun emit(updated: List<String>) {
        slots = updated
        onValueChange(updated.map { it.trim() }.filter { it.isNotEmpty() }.joinToString(","))
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            NeonInputLabel("$label (${slots.count { it.isNotBlank() }} คีย์)")
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { showKeys = !showKeys }, enabled = enabled) {
                    Text(if (showKeys) "ซ่อน" else "แสดง", color = NeonCyan, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = { slots = slots + "" },
                    enabled = enabled,
                    border = BorderStroke(1.dp, NeonCyan),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                ) {
                    Text("+ เพิ่มช่อง", color = NeonCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        slots.forEachIndexed { idx, slotVal ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    colors = neonFieldColors(),
                    value = slotVal,
                    onValueChange = { newText ->
                        val next = slots.toMutableList()
                        val pasted = newText.split(",", "\n", ";").map { it.trim() }
                        if (pasted.size > 1 && pasted.any { it.isNotEmpty() }) {
                            next.removeAt(idx)
                            next.addAll(idx, pasted.filter { it.isNotEmpty() }.ifEmpty { listOf("") })
                        } else {
                            next[idx] = newText
                        }
                        emit(next)
                    },
                    singleLine = true,
                    enabled = enabled,
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("$placeholder #${idx + 1}", color = TxtSub, fontSize = 12.sp) },
                    visualTransformation = if (showKeys) VisualTransformation.None else PasswordVisualTransformation(),
                )
                if (slots.size > 1) {
                    OutlinedButton(
                        onClick = {
                            val next = slots.toMutableList().apply { removeAt(idx) }.ifEmpty { mutableListOf("") }
                            emit(next)
                        },
                        border = BorderStroke(1.dp, Color(0xFFFF5C7A)),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Text("✕", color = Color(0xFFFF5C7A), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
