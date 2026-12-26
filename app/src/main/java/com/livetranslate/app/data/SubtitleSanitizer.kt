package com.livetranslate.app.data

object SubtitleSanitizer {
    const val STRICT_RULE =
        "\nSTRICT RULE: Output ONLY 1 single Thai subtitle line. NEVER reply as a chatbot, NEVER ask questions back, NEVER give multiple options separated by '/', NEVER use emojis, NEVER apologize or explain. If the input is empty, silence, or non-speech noise, output an empty string. Do not use CJK punctuation (。、)."

    private val thinkRx = Regex("""<think>[\s\S]*?</think>""", RegexOption.IGNORE_CASE)
    private val tagRx = Regex("""</?subtitle>""", RegexOption.IGNORE_CASE)
    private val emojiRx = Regex("""[\uD83C-\uDBFF\uDC00-\uDFFF\u2600-\u27BF\uFE0F]+""")
    private val cjkRx = Regex("""[。、，．｡､]+""")
    private val spRx = Regex("""\s+""")
    private val rep1 = Regex("""(\S+)(?:\s+\1){2,}""")
    private val rep2 = Regex("""(\S+\s+\S+)(?:\s+\1){1,}""")
    private val junk = listOf(
        "กรุณาส่งข้อความ", "โปรดส่งข้อความ", "บทสนทนาที่ต้องการให้แปล",
        "ข้อความที่ต้องการให้แปล", "ส่งข้อความมาได้เลย", "ไม่มีข้อความให้แปล",
        "ไม่สามารถแปลได้", "ขออภัย ฉันไม่", "มีอะไรให้ช่วย", "จะให้ช่วยเรื่องอะไร",
        "please provide the text", "please send the text", "no text to translate"
    )
    private val filler = setOf(
        "อืม", "อือ", "อ่า", "อา", "เอ่อ", "อ๋อ", "โอ้", "ใช่", "ครับ", "ค่ะ",
        "ฮะ", "หืม", "อื้อ", "อ๊ะ", "อ๊า", "อ๊าง", "อืมม", "嗯", "啊", "うん", "はい"
    )

    fun cleanTranslation(raw: String): String {
        val noNull = raw.replace(Regex("(?i)\\bnull\\b"), "").replace(Regex("</?[^>]*>"), "").replace("<", "").replace(">", "").replace(Regex("\\s{2,}"), " ").trim()
        if (noNull.isBlank()) return ""
        if (raw.isBlank()) return ""
        var t = thinkRx.replace(raw, "")
        t = emojiRx.replace(tagRx.replace(t, ""), "")
        t = cjkRx.replace(t, " ").replace("\n", " ")
        t = spRx.replace(t, " ").trim().trim('"', '“', '”')
        if (t.contains(" / ")) t = t.substringBefore(" / ").trim()
        if (t.isBlank() || junk.any { t.lowercase().contains(it) }) return ""
        t = spRx.replace(rep2.replace(rep1.replace(t, "$1"), "$1"), " ").trim()
        val w = t.split(" ").filter { it.isNotBlank() }
        if (w.size >= 3 && w.all { it.trim('.', ',', '!', '?', '~', '…') in filler }) return ""
        return t
    }
}
