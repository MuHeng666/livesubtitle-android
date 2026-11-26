package com.livesubtitle.app.translate

import android.content.Context
import android.util.Log
import com.livesubtitle.app.core.EngineConfig
import com.livesubtitle.app.core.LanguageCatalog
import com.livesubtitle.app.core.NetworkMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * 翻译引擎。
 * 在线：调用 OpenAI 兼容端点（DeepSeek / 通义 / OpenAI 均可），带上下文，
 *       提示词要求保留语气与情绪，避免机翻腔。
 * 离线：使用内置短语词典 + 规则兜底。质量有限，但飞行模式下可用。
 */
class TranslationEngine(
    private val context: Context,
    private val config: EngineConfig,
    private val mode: NetworkMode,
    private val sourceLang: String,
    private val targetLang: String
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    private val history = ArrayDeque<Pair<String, String>>()

    companion object {
        private const val TAG = "TranslationEngine"
    }

    suspend fun translate(text: String): String = withContext(Dispatchers.IO) {
        if (text.isBlank()) return@withContext ""
        val onlineAllowed = when (mode) {
            NetworkMode.OFFLINE -> false
            else -> config.useCloudWhenOnline && config.cloudKey.isNotBlank()
        }
        val result = if (onlineAllowed) cloudTranslate(text) else null
        val finalResult = result ?: OfflineDictionary.translate(text, sourceLang, targetLang)
        history.addLast(text to finalResult)
        while (history.size > 6) history.removeFirst()
        finalResult
    }

    private fun cloudTranslate(text: String): String? {
        return try {
            val contextLines = StringBuilder()
            for ((src, dst) in history) {
                contextLines.append("原文: ").append(src).append("\n译文: ").append(dst).append("\n")
            }
            val sourceName = LanguageCatalog.find(sourceLang)?.englishName ?: sourceLang
            val targetName = LanguageCatalog.TARGET.englishName
            val prompt = buildString {
                append("You are a professional subtitle translator for films and anime. ")
                append("Translate the following line from ${sourceName} to ${targetName}. ")
                append("Requirements: preserve emotion, tone, and contextual meaning; ")
                append("use natural colloquial ${targetName}; keep it concise; ")
                append("output ONLY the translated text without explanation.\n\n")
                if (contextLines.isNotEmpty()) {
                    append("Previous lines (context, do not translate):\n")
                    append(contextLines.toString()).append("\n")
                }
                append("Current line: ").append(text)
            }

            val messages = JSONArray().put(
                JSONObject().put("role", "user").put("content", prompt)
            )
            val body = JSONObject()
                .put("model", config.cloudModel)
                .put("messages", messages)
                .put("temperature", 0.3)
                .put("max_tokens", 300)
                .toString()
                .toRequestBody("application/json; charset=utf-8".toMediaType())

            val request = Request.Builder()
                .url(config.cloudEndpoint)
                .addHeader("Authorization", "Bearer ${config.cloudKey}")
                .post(body)
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w(TAG, "cloud http ${response.code}")
                    return null
                }
                val json = JSONObject(response.body?.string().orEmpty())
                val choices = json.optJSONArray("choices") ?: return null
                if (choices.length() == 0) return null
                choices.getJSONObject(0)
                    .optJSONObject("message")
                    ?.optString("content")
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
            }
        } catch (e: Exception) {
            Log.w(TAG, "cloud translate failed", e)
            null
        }
    }
}
