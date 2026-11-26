package com.livesubtitle.app.core

import android.content.Context
import android.content.SharedPreferences

fun audioSourceFrom(value: String): AudioSource =
    AudioSource.values().firstOrNull { it.value == value } ?: AudioSource.MIC

fun networkModeFrom(value: String): NetworkMode =
    NetworkMode.values().firstOrNull { it.value == value } ?: NetworkMode.AUTO

class SettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("livesubtitle", Context.MODE_PRIVATE)

    var sourceLanguage: String
        get() = prefs.getString("source_lang", "ja") ?: "ja"
        set(value) = prefs.edit().putString("source_lang", value).apply()

    var targetLanguage: String
        get() = prefs.getString("target_lang", "zh") ?: "zh"
        set(value) = prefs.edit().putString("target_lang", value).apply()

    var audioSource: AudioSource
        get() = audioSourceFrom(prefs.getString("audio_source", "mic") ?: "mic")
        set(value) = prefs.edit().putString("audio_source", value.value).apply()

    var networkMode: NetworkMode
        get() = networkModeFrom(prefs.getString("network_mode", "auto") ?: "auto")
        set(value) = prefs.edit().putString("network_mode", value.value).apply()

    var textSize: Float
        get() = prefs.getFloat("text_size", 18f)
        set(value) = prefs.edit().putFloat("text_size", value).apply()

    var textColor: Int
        get() = prefs.getInt("text_color", 0xFFFFFFFF.toInt())
        set(value) = prefs.edit().putInt("text_color", value).apply()

    var bgColor: Int
        get() = prefs.getInt("bg_color", 0x99000000.toInt())
        set(value) = prefs.edit().putInt("bg_color", value).apply()

    var showOriginal: Boolean
        get() = prefs.getBoolean("show_original", true)
        set(value) = prefs.edit().putBoolean("show_original", value).apply()

    var widthDp: Int
        get() = prefs.getInt("width_dp", 320)
        set(value) = prefs.edit().putInt("width_dp", value).apply()

    var positionY: Int
        get() = prefs.getInt("position_y", -1)
        set(value) = prefs.edit().putInt("position_y", value).apply()

    var cloudEndpoint: String
        get() = prefs.getString("cloud_endpoint", "https://api.deepseek.com/v1/chat/completions")
            ?: "https://api.deepseek.com/v1/chat/completions"
        set(value) = prefs.edit().putString("cloud_endpoint", value).apply()

    var cloudKey: String
        get() = prefs.getString("cloud_key", "") ?: ""
        set(value) = prefs.edit().putString("cloud_key", value).apply()

    var cloudModel: String
        get() = prefs.getString("cloud_model", "deepseek-chat") ?: "deepseek-chat"
        set(value) = prefs.edit().putString("cloud_model", value).apply()

    var downloadedPacks: Set<String>
        get() = prefs.getStringSet("downloaded_packs", emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet("downloaded_packs", value).apply()

    fun markDownloaded(code: String) {
        downloadedPacks = downloadedPacks + code
    }

    fun removeDownloaded(code: String) {
        downloadedPacks = downloadedPacks - code
    }
}
