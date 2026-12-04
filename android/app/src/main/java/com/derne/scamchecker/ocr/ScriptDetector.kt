package com.derne.scamchecker.ocr

data class ScriptDetection(
    val language: String,
    val containsKannada: Boolean
)

/** Classifies supported scripts from text without depending on Android or ML Kit classes. */
object ScriptDetector {
    fun detect(text: String): ScriptDetection {
        var latin = 0
        var devanagari = 0
        var kannada = 0
        var index = 0
        while (index < text.length) {
            val codePoint = text.codePointAt(index)
            if (Character.isLetter(codePoint)) {
                when (Character.UnicodeScript.of(codePoint)) {
                    Character.UnicodeScript.LATIN -> latin++
                    Character.UnicodeScript.DEVANAGARI -> devanagari++
                    Character.UnicodeScript.KANNADA -> kannada++
                    else -> Unit
                }
            }
            index += Character.charCount(codePoint)
        }
        val language = when {
            latin > 0 && devanagari > 0 -> "mixed"
            devanagari > 0 -> "hi"
            latin > 0 -> "en"
            else -> "unknown"
        }
        return ScriptDetection(language, containsKannada = kannada > 0)
    }
}

/** Detects explicit OEM or app capture-protection text in OCR without examining pixels. */
object ScreenProtectionTextPolicy {
    private val warningPatterns = listOf(
        Regex("\\bapp\\s+protection\\s+from\\s+external\\s+apps\\b", RegexOption.IGNORE_CASE),
        Regex("\\bprotected\\s+from\\s+(?:screen\\s+)?capture\\b", RegexOption.IGNORE_CASE),
        Regex("\\bscreen\\s+capture\\s+blocked\\b", RegexOption.IGNORE_CASE)
    )

    fun isProtectionWarning(text: String): Boolean = warningPatterns.any { it.containsMatchIn(text) }
}
