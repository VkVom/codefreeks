package com.derne.scamchecker.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScriptDetectorTest {
    @Test
    fun detectsEnglishAndDigitsAsEnglish() {
        assertEquals("en", ScriptDetector.detect("SBI: OTP 482913").language)
    }

    @Test
    fun detectsHindiDevanagari() {
        assertEquals("hi", ScriptDetector.detect("आपका खाता बंद हो जाएगा").language)
    }

    @Test
    fun detectsMixedLatinAndDevanagari() {
        assertEquals("mixed", ScriptDetector.detect("SBI आपका OTP 482913").language)
    }

    @Test
    fun detectsKannadaWithoutClaimingItWasOcrSupported() {
        val detected = ScriptDetector.detect("ನಿಮ್ಮ ಖಾತೆ ಸ್ಥಗಿತಗೊಳ್ಳುತ್ತದೆ")
        assertEquals("unknown", detected.language)
        assertTrue(detected.containsKannada)
    }

    @Test
    fun digitsAndPunctuationDoNotImplyLanguage() {
        val detected = ScriptDetector.detect("482913 !!!")
        assertEquals("unknown", detected.language)
        assertFalse(detected.containsKannada)
    }
}
