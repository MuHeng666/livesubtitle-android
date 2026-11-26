package com.livesubtitle.app.core

data class LanguageDef(
    val code: String,
    val name: String,
    val englishName: String,
    val asrLocale: String,
    val packSizeMb: Int,
    val bundled: Boolean = false
)

data class SubtitleItem(
    val original: String,
    val translated: String,
    val timestamp: Long
)

enum class AudioSource(val value: String) {
    MIC("mic"),
    INTERNAL("internal")
}

enum class NetworkMode(val value: String) {
    AUTO("auto"),
    DOMESTIC("domestic"),
    VPN("vpn"),
    OFFLINE("offline")
}

data class SubtitleStyle(
    val textSize: Float = 18f,
    val textColor: Int = 0xFFFFFFFF.toInt(),
    val bgColor: Int = 0x99000000.toInt(),
    val cornerRadius: Float = 12f,
    val showOriginal: Boolean = true,
    val widthDp: Int = 320,
    val positionY: Int = -1
)

data class EngineConfig(
    val cloudEndpoint: String = "https://api.deepseek.com/v1/chat/completions",
    val cloudKey: String = "",
    val cloudModel: String = "deepseek-chat",
    val useCloudWhenOnline: Boolean = true,
    val offlineEngine: String = "builtin"
)
