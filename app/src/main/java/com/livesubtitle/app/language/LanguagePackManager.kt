package com.livesubtitle.app.language

import android.content.Context
import com.livesubtitle.app.core.LanguageDef
import com.livesubtitle.app.core.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 语言包管理。
 * 系统 SpeechRecognizer 的离线识别包由用户在系统设置中下载，本管理器负责：
 * 1. 记录每个语种包的安装状态
 * 2. 引导跳转到系统语言包下载页
 * 3. 预留模型文件目录，供 sherpa-onnx 引擎替换时使用
 */
class LanguagePackManager(
    private val context: Context,
    private val settings: SettingsStore
) {
    private val packsDir: File
        get() = File(context.filesDir, "models").apply { if (!exists()) mkdirs() }

    fun isDownloaded(lang: LanguageDef): Boolean {
        if (lang.bundled) return true
        return settings.downloadedPacks.contains(lang.code) ||
            File(packsDir, lang.code).exists()
    }

    fun modelDir(lang: LanguageDef): File = File(packsDir, lang.code).apply {
        if (!exists()) mkdirs()
    }

    fun markDownloaded(lang: LanguageDef) {
        settings.markDownloaded(lang.code)
        modelDir(lang).mkdirs()
    }

    fun remove(lang: LanguageDef) {
        settings.removeDownloaded(lang.code)
        File(packsDir, lang.code).deleteRecursively()
    }

    /** 跳转到系统设置，用户自行下载对应语种的离线识别包 */
    fun openSystemLanguageSettings() {
        val intent = android.content.Intent("com.android.settings.TTS_SETTINGS").apply {
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            val fallback = android.content.Intent(android.provider.Settings.ACTION_LOCALE_SETTINGS).apply {
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallback)
        }
    }
}
