package com.livetranslate.app.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder

object WavEncoder {
    fun pcm16Mono(pcm: ByteArray, sampleRate: Int): ByteArray =
        ByteBuffer.allocate(44 + pcm.size).order(ByteOrder.LITTLE_ENDIAN)
            .put("RIFF".toByteArray()).putInt(36 + pcm.size).put("WAVEfmt ".toByteArray())
            .putInt(16).putShort(1).putShort(1).putInt(sampleRate).putInt(sampleRate * 2)
            .putShort(2).putShort(16).put("data".toByteArray()).putInt(pcm.size).put(pcm)
            .array()
}
