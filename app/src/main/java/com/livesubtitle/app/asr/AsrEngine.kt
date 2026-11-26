package com.livesubtitle.app.asr

import android.content.Context
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.livesubtitle.app.core.LanguageCatalog
import java.util.Locale

/**
 * ASR 引擎。
 * 默认使用 Android 系统 SpeechRecognizer，支持离线语言包（系统设置里下载）。
 *
 * 断句策略：系统识别器按静音自然分段，onResults 返回完整句；
 * onPartialResults 作为实时预览。句子结束即触发翻译并清空上一句，
 * 符合「一句一现、整句消失、不堆叠」的要求。
 *
 * 可选增强：接入 sherpa-onnx SenseVoice，见 README「引擎替换」章节。
 */
class AsrEngine(
    private val context: Context,
    private val locale: String,
    private val onPartial: (String) -> Unit,
    private val onFinal: (String) -> Unit
) {
    private var recognizer: SpeechRecognizer? = null
    @Volatile private var running = false

    companion object {
        private const val TAG = "AsrEngine"
    }

    fun start() {
        stop()
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            Log.e(TAG, "system SpeechRecognizer unavailable")
            onFinal("语音识别不可用：系统未安装识别服务")
            return
        }
        recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                Log.w(TAG, "recognizer error: $error")
                if (running) startListening()
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
                if (text.isNotBlank()) onPartial(text)
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
                if (text.isNotBlank()) onFinal(text)
                if (running) startListening()
            }
        })
        running = true
        startListening()
    }

    private fun startListening() {
        val intent = android.content.Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        try {
            recognizer?.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "startListening failed", e)
        }
    }

    fun isLocaleSupported(locale: String): Boolean {
        // getAvailableLanguages 在不同 SDK 版本的签名不一致，用反射兼容处理。
        // 反射失败时退化为「只要设备能识别就认为支持」，避免误判导致功能不可用。
        return try {
            val method = SpeechRecognizer::class.java.getMethod(
                "getAvailableLanguages", android.content.Context::class.java
            )
            @Suppress("UNCHECKED_CAST")
            val langs = method.invoke(null, context) as? java.util.Collection<String>
            langs?.any { lang ->
                lang.equals(locale, ignoreCase = true) ||
                    lang.startsWith(locale.substringBefore('-'), ignoreCase = true)
            } ?: SpeechRecognizer.isRecognitionAvailable(context)
        } catch (e: Exception) {
            Log.w(TAG, "getAvailableLanguages unavailable, fallback", e)
            SpeechRecognizer.isRecognitionAvailable(context)
        }
    }

    fun stop() {
        running = false
        recognizer?.let {
            try { it.stopListening() } catch (_: Exception) {}
            it.destroy()
        }
        recognizer = null
    }
}
