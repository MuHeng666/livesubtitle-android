package com.livesubtitle.app.core

object LanguageCatalog {
    val TARGET = LanguageDef("zh", "中文", "Chinese", "zh-CN", 0, true)

    val SOURCES = listOf(
        LanguageDef("ja", "日语", "Japanese", "ja-JP", 220),
        LanguageDef("en", "英语", "English", "en-US", 180, true),
        LanguageDef("fr", "法语", "French", "fr-FR", 160),
        LanguageDef("de", "德语", "German", "de-DE", 160),
        LanguageDef("ru", "俄语", "Russian", "ru-RU", 180),
        LanguageDef("hi", "印地语", "Hindi", "hi-IN", 190),
        LanguageDef("cs", "捷克语", "Czech", "cs-CZ", 170),
        LanguageDef("es", "西班牙语", "Spanish", "es-ES", 160),
        LanguageDef("th", "泰语", "Thai", "th-TH", 170),
        LanguageDef("vi", "越南语", "Vietnamese", "vi-VN", 165),
        LanguageDef("id", "印尼语", "Indonesian", "id-ID", 160),
        LanguageDef("ms", "马来语", "Malay", "ms-MY", 160),
        LanguageDef("fil", "菲律宾语", "Filipino", "fil-PH", 165),
        LanguageDef("my", "缅甸语", "Burmese", "my-MM", 175),
        LanguageDef("km", "高棉语", "Khmer", "km-KH", 175),
        LanguageDef("lo", "老挝语", "Lao", "lo-LA", 175)
    )

    fun find(code: String): LanguageDef? = SOURCES.firstOrNull { it.code == code }
}
