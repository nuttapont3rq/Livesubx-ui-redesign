package com.livetranslate.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SubtitleSanitizerTest {
    @Test
    fun blankAndNullOutputAreRemoved() {
        assertEquals("", SubtitleSanitizer.cleanTranslation("   "))
        assertEquals("", SubtitleSanitizer.cleanTranslation("null"))
    }

    @Test
    fun adjacentRepeatedWordsAreCollapsed() {
        assertEquals("ใช่", SubtitleSanitizer.cleanTranslation("ใช่ ใช่ ใช่"))
    }

    @Test
    fun oversizedOutputIsRejected() {
        assertEquals("", SubtitleSanitizer.cleanTranslation("ก".repeat(501)))
    }
}
