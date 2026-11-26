package com.livesubtitle.app.translate

/**
 * 离线兜底词典。覆盖常见动漫口语句与寒暄语。
 * 这是有意的降级方案：飞行模式且未配置云端时至少能出字幕，
 * 但质量远不如云端 LLM，README 里已明确说明。
 */
object OfflineDictionary {
    private val jaZh = mapOf(
        "おはよう" to "早上好",
        "こんにちは" to "你好",
        "こんばんは" to "晚上好",
        "ありがとう" to "谢谢",
        "すみません" to "抱歉",
        "ごめんなさい" to "对不起",
        "お願いします" to "拜托了",
        "大丈夫" to "没关系",
        "やばい" to "糟了",
        "すごい" to "好厉害",
        "本当に" to "真的",
        "そうです" to "是的",
        "違います" to "不对",
        "行こう" to "我们走吧",
        "待って" to "等一下",
        "止めて" to "住手",
        "助けて" to "救命",
        "何?" to "什么？",
        "なんで" to "为什么",
        "どうして" to "为什么",
        "わかった" to "明白了",
        "わからない" to "不明白",
        "大好き" to "最喜欢了",
        "好きです" to "我喜欢你",
        "お前" to "你",
        "俺" to "我",
        "仆" to "我"
    )

    private val enZh = mapOf(
        "hello" to "你好", "thank you" to "谢谢", "sorry" to "抱歉",
        "yes" to "是的", "no" to "不", "okay" to "好的",
        "let's go" to "我们走吧", "wait" to "等一下", "stop" to "住手",
        "help" to "救命", "why" to "为什么", "what" to "什么"
    )

    private val thZh = mapOf(
        "สวัสดี" to "你好", "ขอบคุณ" to "谢谢", "ขอโทษ" to "抱歉",
        "ใช่" to "是的", "ไม่" to "不", "โอเค" to "好的",
        "ไปกันเถอะ" to "我们走吧", "รอสักครู่" to "等一下",
        "ช่วยด้วย" to "救命", "ทำไม" to "为什么"
    )

    private val viZh = mapOf(
        "xin chào" to "你好", "cảm ơn" to "谢谢", "xin lỗi" to "抱歉",
        "vâng" to "是的", "không" to "不", "được rồi" to "好的",
        "đi thôi" to "我们走吧", "đợi một chút" to "等一下",
        "cứu tôi" to "救命", "tại sao" to "为什么"
    )

    private val idZh = mapOf(
        "halo" to "你好", "terima kasih" to "谢谢", "maaf" to "抱歉",
        "ya" to "是的", "tidak" to "不", "oke" to "好的",
        "yuk pergi" to "我们走吧", "tunggu" to "等一下",
        "tolong" to "救命", "kenapa" to "为什么"
    )

    private val msZh = mapOf(
        "hello" to "你好", "terima kasih" to "谢谢", "maaf" to "抱歉",
        "ya" to "是的", "tidak" to "不", "ok" to "好的",
        "jom pergi" to "我们走吧", "tunggu" to "等一下",
        "tolong" to "救命", "kenapa" to "为什么"
    )

    private val filZh = mapOf(
        "kamusta" to "你好", "salamat" to "谢谢", "pasensya" to "抱歉",
        "oo" to "是的", "hindi" to "不", "okay" to "好的",
        "tayo na" to "我们走吧", "hintay" to "等一下",
        "saklolo" to "救命", "bakit" to "为什么"
    )

    fun translate(text: String, source: String, target: String): String {
        if (target != "zh") return text
        val cleaned = text.trim().trimEnd('。', '！', '？', '.', '!', '?', '।', '。')
        val dict = when (source) {
            "ja" -> jaZh
            "en" -> enZh
            "th" -> thZh
            "vi" -> viZh
            "id" -> idZh
            "ms" -> msZh
            "fil" -> filZh
            else -> emptyMap()
        }
        dict[cleaned]?.let { return it }
        for ((k, v) in dict) {
            if (cleaned.contains(k, ignoreCase = true)) return v
        }
        return "（离线模式）$text"
    }
}
