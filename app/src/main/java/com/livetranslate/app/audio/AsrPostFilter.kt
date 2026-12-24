package com.livetranslate.app.audio

/** ตัดคำหลอนของ ASR (พอร์ตจาก SubX Studio v2 AsrPostFilter.java) */
class AsrPostFilter(private val now: () -> Long = System::currentTimeMillis) {
    private var previous = ""
    private var previousAt = 0L

    /** คืนข้อความที่สะอาดแล้ว หรือ "" ถ้าควรทิ้ง */
    fun clean(raw: String, sourceLanguage: String = "auto"): String {
        val t = TAGS.replace(raw, "").trim()
        if (t.isEmpty() || PUNCT_ONLY.matches(t) || OUTRO.containsMatchIn(t)) return ""
        if (MOAN.matches(t) || BREATH.matches(t) || t.lowercase() in SINGLE_WORDS) return ""
        if (sourceLanguage.lowercase() in CJK && LATIN_SHORT.matches(t)) return ""
        val time = now()
        val repeated = t == previous && time - previousAt < REPEAT_WINDOW_MS
        previous = t
        previousAt = time
        return if (repeated) "" else t
    }

    fun reset() {
        previous = ""
        previousAt = 0L
    }

    private companion object {
        const val REPEAT_WINDOW_MS = 3_500L
        val CJK = setOf("ja", "zh", "ko")
        val TAGS = Regex("""<\|[^|>]*\|>""")
        val PUNCT_ONLY = Regex("""^[\s.。,、?？!！…\-~—_♪♫]+$""")
        val OUTRO = Regex(
            """(ご視聴ありがとう|チャンネル登録|高評価|字幕作成|提供でお送り|最後までご覧|""" +
                """thank you for watching|thanks for watching|please subscribe|amara\.org|subtitles by|translated by|""" +
                """ขอบคุณที่รับชม|กดติดตาม|กดไลค์|^[(\[（【](?:音楽|拍手|笑|music|applause|laughter|silence)[)\]）】]$)""",
            RegexOption.IGNORE_CASE,
        )
        val MOAN = Regex("""^[あぁうぅおぉんっアァウゥオォンッー〜~….。,、!！?？\s]+$""")
        val BREATH = Regex(
            """^(?:(?:はぁ|はあ|はっ|ふぅ|ふう|ふっ|ひっ|ひぃ|やぁ|やっ|あん|んあ|あっ|うっ|おっ|んっ|嗯|啊|哦|唔|응|아|으)[ー〜~っ….。,、!！?？\s]*){1,5}$""",
        )
        val LATIN_SHORT = Regex("""^[A-Za-z0-9\s.。,!?]{1,12}$""")
        val SINGLE_WORDS = (
            "the,i,yeah,okay,ok,oh,no,but,so,all,yes,m,h,w,b,a,um,uh,hmm"
                .split(",").flatMap { listOf(it, "$it.", "$it。") } + listOf("thank you.", "thanks.")
            ).toSet()
    }
}
