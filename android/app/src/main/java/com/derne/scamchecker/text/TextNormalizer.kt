package com.derne.scamchecker.text

object TextNormalizer {
    private val digitConfusionToken = Regex("(?<![A-Za-z0-9])(?=[0-9OolI]{4,})(?=(?:[0-9OolI]*[0-9]){3,})[0-9OolI]+(?![A-Za-z0-9])")
    private val repeatedHorizontalWhitespace = Regex("[ \\t]{2,}")
    private val repeatedBlankLines = Regex("\\n{3,}")

    fun normalize(rawText: String): String {
        val lineNormalized = rawText
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace('\u00A0', ' ')
            .filterNot { it == '\u200B' || it == '\uFEFF' || it == '\uE000' || it == '\uE001' }

        val digitNormalized = buildString(lineNormalized.length) {
            var offset = 0
            while (offset < lineNormalized.length) {
                val codePoint = lineNormalized.codePointAt(offset)
                if (Character.getType(codePoint) == Character.DECIMAL_DIGIT_NUMBER.toInt()) {
                    val digit = Character.digit(codePoint, 10)
                    append(if (digit in 0..9) ('0'.code + digit).toChar() else Character.toChars(codePoint).concatToString())
                } else {
                    appendCodePoint(codePoint)
                }
                offset += Character.charCount(codePoint)
            }
        }

        val confusionsFixed = digitConfusionToken.replace(digitNormalized) { match ->
            match.value.map { character ->
                when (character) {
                    'O', 'o' -> '0'
                    'l', 'I' -> '1'
                    else -> character
                }
            }.joinToString("")
        }

        return confusionsFixed
            .split('\n')
            .joinToString("\n") { line -> repeatedHorizontalWhitespace.replace(line, " ").trim() }
            .replace(repeatedBlankLines, "\n\n")
            .trim()
    }
}
