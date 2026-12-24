package com.livetranslate.app.audio

/** ตัดช่วงเงียบ: ก้อนเสียง 16 kHz mono PCM16 ต้องมีเฟรมที่ดังพอรวมกันอย่างน้อย 300 ms */
object SpeechGate {
    const val DEFAULT_THRESHOLD = 0.008f
    private const val FRAME_BYTES = 960 // 30 ms
    private const val MIN_VOICED_FRAMES = 10

    fun hasSpeech(pcm: ByteArray, threshold: Float = DEFAULT_THRESHOLD): Boolean {
        val limit = threshold * 32768.0
        var voiced = 0
        var start = 0
        while (start + FRAME_BYTES <= pcm.size) {
            var sum = 0.0
            var i = start
            while (i < start + FRAME_BYTES) {
                val s = ((pcm[i + 1].toInt() shl 8) or (pcm[i].toInt() and 0xff)).toShort().toDouble()
                sum += s * s
                i += 2
            }
            if (kotlin.math.sqrt(sum / (FRAME_BYTES / 2)) >= limit && ++voiced >= MIN_VOICED_FRAMES) return true
            start += FRAME_BYTES
        }
        return false
    }
}
