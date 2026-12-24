package com.livetranslate.app.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioFilterTest {
    @Test fun silenceIsRejected() = assertFalse(SpeechGate.hasSpeech(ByteArray(32_000)))

    @Test fun loudAudioIsAccepted() =
        assertTrue(SpeechGate.hasSpeech(ByteArray(32_000) { if (it % 2 == 1) 0x10 else 0 }))

    @Test fun hallucinationsAreDropped() {
        val filter = AsrPostFilter { 0L }
        listOf("ご視聴ありがとうございました", "ขอบคุณที่รับชมครับ", "はぁ…はぁ", "yeah.", "[Music]", "。。。")
            .forEach { assertEquals(it, "", filter.clean(it)) }
    }

    @Test fun realSpeechIsKeptOnceWithinWindow() {
        var time = 0L
        val filter = AsrPostFilter { time }
        assertEquals("はい、行きます", filter.clean("<|ja|>はい、行きます"))
        time = 1_000L
        assertEquals("", filter.clean("はい、行きます"))
        time = 10_000L
        assertEquals("はい、行きます", filter.clean("はい、行きます"))
    }
}
