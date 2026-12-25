package com.livetranslate.app.ui.settings

import android.content.Context
import com.livetranslate.app.data.SubtitleSanitizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class NeonTranslateResult(
    val translatedText: String,
    val providerName: String,
    val didFallback: Boolean,
    val latencyMs: Long
)

object NeonLivePipelineClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(35, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    private val WAV_MEDIA = "audio/wav".toMediaType()

    suspend fun transcribeSenseVoiceWav(context: Context, wavBytes: ByteArray): String = withContext(Dispatchers.IO) {
        val cfg = NeonProfileStore.load(context)
        val urlStr = cfg.senseVoiceUrl.trim()
        require(urlStr.isNotEmpty()) { "ยังไม่ได้ตั้งค่า SenseVoice URL" }
        val form = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("model", cfg.senseVoiceModel.trim().ifEmpty { "sensevoice" })
            .addFormDataPart("response_format", "json")
            .addFormDataPart("file", "chunk.wav", wavBytes.toRequestBody(WAV_MEDIA))
        if (cfg.sourceLanguage.isNotBlank() && cfg.sourceLanguage != "auto") form.addFormDataPart("language", cfg.sourceLanguage)
        val req = Request.Builder().url(urlStr).post(form.build()).apply {
            if (cfg.senseVoiceKey.isNotBlank()) header("Authorization", "Bearer ${cfg.senseVoiceKey.trim()}")
        }.build()
        http.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException(ApiErrorMapper.toThaiMessage(resp.code, body))
            runCatching { JSONObject(body).optString("text", "").trim() }.getOrElse { body.trim() }
        }
    }

    suspend fun translateWithFallback(
        context: Context, sourceText: String, previousLines: List<String> = emptyList()
    ): NeonTranslateResult = withContext(Dispatchers.IO) {
        val cfg = NeonProfileStore.load(context)
        val clean = sourceText.trim()
        if (clean.isEmpty()) return@withContext NeonTranslateResult("", "empty", false, 0L)
        val primary = cfg.profiles.firstOrNull { it.id == cfg.primaryProfileId } ?: cfg.profiles.firstOrNull()
        val fallback = cfg.profiles.firstOrNull { it.id == cfg.fallbackProfileId && it.id != primary?.id }
        val sys = buildSystemPrompt(cfg)
        val user = buildUserPayload(clean, previousLines)
        val t0 = System.currentTimeMillis()
        var primaryErr: Exception? = null
        if (primary != null && primary.apiKey.isNotBlank()) {
            try {
                val out = callProfileWithKeyRotation(primary, sys, user)
                return@withContext NeonTranslateResult(out, primary.name, false, System.currentTimeMillis() - t0)
            } catch (e: Exception) { primaryErr = e }
        }
        if (fallback != null && fallback.apiKey.isNotBlank()) {
            val out = callProfileWithKeyRotation(fallback, sys, user)
            return@withContext NeonTranslateResult(out, "${fallback.name} (Fallback)", true, System.currentTimeMillis() - t0)
        }
        throw (primaryErr ?: IllegalStateException("กรุณาใส่ API Key ในหน้าตั้งค่า AI แปลภาษา"))
    }

    private fun buildSystemPrompt(cfg: NeonConfigState): String = buildString {
        append(cfg.customPrompt.ifBlank { NeonConfigState.DEFAULT_PROMPT })
        if (cfg.systemMemory.isNotBlank()) append("\n\n[System Memory / ข้อมูลประจำเรื่อง]\n").append(cfg.systemMemory.trim())
        append("\n\n[กฎเหล็กซับไตเติล] คุณคือเครื่องแปลซับไตเติล (ไม่ใช่แชตบอท) แปลเฉพาะข้อความในแท็ก <subtitle> เป็นซับภาษาไทยที่กระชับเพียง 1 ประโยคเดียว ห้ามตอบโต้ ห้ามถามกลับ ห้ามเสนอหลายตัวเลือกคั่นด้วย / ห้ามใส่อิโมจิ ห้ามใส่ <think> หรือคำอธิบาย")
    }

    private fun buildUserPayload(currentLine: String, previousLines: List<String>): String = buildString {
        if (previousLines.isNotEmpty()) {
            append("[บริบทก่อนหน้า — อ้างอิงความต่อเนื่องและสรรพนามเท่านั้น ห้ามแปลซ้ำ]\n")
            previousLines.forEach { append("- ").append(it).append('\n') }
            append('\n')
        }
        append("แปลเฉพาะข้อความในแท็กนี้เป็นซับไตเติลภาษาไทย 1 บรรทัด (ห้ามตอบโต้):\n<subtitle>\n")
        append(currentLine).append("\n</subtitle>")
    }

    private val profileKeyCursors = java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.atomic.AtomicInteger>()

    private fun callProfileWithKeyRotation(profile: NeonAiProfile, sys: String, user: String): String {
        val keys = profile.apiKey.split(",", "\n", ";").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (keys.isEmpty()) throw IllegalStateException("ไม่พบ API Key สำหรับ ${profile.name}")
        val cursor = profileKeyCursors.getOrPut(profile.id) { java.util.concurrent.atomic.AtomicInteger(0) }
        val startIdx = Math.floorMod(cursor.getAndIncrement(), keys.size)
        var lastErr: Exception? = null
        for (offset in keys.indices) {
            val k = keys[(startIdx + offset) % keys.size]
            try { return callSingle(profile, k, sys, user) } catch (e: Exception) { lastErr = e }
        }
        throw (lastErr ?: IllegalStateException("ไม่พบ API Key สำหรับ ${profile.name}"))
    }

    private fun callSingle(profile: NeonAiProfile, key: String, sys: String, user: String): String {
        if (profile.type.equals("gemini", ignoreCase = true)) {
            val model = profile.model.trim().ifEmpty { "gemini-3.5-flash-lite" }
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$key"
            val safety = JSONArray().apply {
                listOf("HARM_CATEGORY_HARASSMENT", "HARM_CATEGORY_HATE_SPEECH", "HARM_CATEGORY_SEXUALLY_EXPLICIT", "HARM_CATEGORY_DANGEROUS_CONTENT")
                    .forEach { put(JSONObject().put("category", it).put("threshold", "BLOCK_NONE")) }
            }
            val body = JSONObject().apply {
                put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", sys))))
                put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", user)))))
                put("generationConfig", JSONObject().put("temperature", 0.35))
                put("safetySettings", safety)
            }
            val (code, resp) = postJson(url, null, body.toString())
            if (code !in 200..299) throw IllegalStateException(ApiErrorMapper.toThaiMessage(code, resp))
            val text = JSONObject(resp).optJSONArray("candidates")?.optJSONObject(0)
                ?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)?.optString("text", "").orEmpty()
            return SubtitleSanitizer.cleanTranslation(stripThink(text))
        } else {
            val base = profile.baseUrl.trim().removeSuffix("/")
            val endpoint = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
            val model = profile.model.trim().ifEmpty { "qwen/qwen3.8-27b" }
            val body = JSONObject().apply {
                put("model", model); put("temperature", 0.35); put("max_tokens", 350)
                val lower = model.lowercase()
                if (lower.contains("qwen3.8") || lower.contains("qwen3.6")) put("reasoning_effort", "none")
                else if (lower.contains("qwen3")) put("reasoning_format", "hidden")
                else if (lower.contains("gpt-oss")) put("reasoning_effort", "low")
                put("messages", JSONArray().put(JSONObject().put("role", "system").put("content", sys)).put(JSONObject().put("role", "user").put("content", user)))
            }
            val (code, resp) = postJson(endpoint, key, body.toString())
            if (code !in 200..299) throw IllegalStateException(ApiErrorMapper.toThaiMessage(code, resp))
            val text = JSONObject(resp).optJSONArray("choices")?.optJSONObject(0)
                ?.optJSONObject("message")?.optString("content", "").orEmpty()
            return SubtitleSanitizer.cleanTranslation(stripThink(text))
        }
    }

    private fun stripThink(raw: String): String = raw.replace(Regex("<think>[\\s\\S]*?</think>"), "").trim()

    private fun postJson(url: String, bearerKey: String?, payload: String): Pair<Int, String> {
        val req = Request.Builder().url(url).post(payload.toRequestBody(JSON_MEDIA)).apply {
            if (!bearerKey.isNullOrBlank()) header("Authorization", "Bearer $bearerKey")
        }.build()
        http.newCall(req).execute().use { resp -> return resp.code to (resp.body?.string().orEmpty()) }
    }
}
