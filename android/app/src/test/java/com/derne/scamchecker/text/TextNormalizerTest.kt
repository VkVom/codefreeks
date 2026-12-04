package com.derne.scamchecker.text

import org.junit.Assert.assertEquals
import org.junit.Test

class TextNormalizerTest {
    @Test
    fun convertsDecimalDigitsFromHindiKannadaAndFullWidthScripts() {
        assertEquals("0123456789", TextNormalizer.normalize("०१२३४५६७८९"))
        assertEquals("0123456789", TextNormalizer.normalize("೦೧೨೩೪೫೬೭೮೯"))
        assertEquals("0123456789", TextNormalizer.normalize("０１２３４５６７８９"))
    }

    @Test
    fun normalizesInvisibleWhitespaceAndLineEndings() {
        assertEquals(
            "First line\nsecond line\n\nthird",
            TextNormalizer.normalize("\uFEFFFirst\u00A0\u00A0line\r\nsecond\u200B line\r\n\r\n\r\nthird\n")
        )
    }

    @Test
    fun fixesOcrDigitConfusionsOnlyInMostlyNumericTokens() {
        assertEquals("482911", TextNormalizer.normalize("48291l"))
        assertEquals("COOL SBI", TextNormalizer.normalize("COOL SBI"))
        assertEquals("O0lI", TextNormalizer.normalize("O0lI"))
    }

    @Test
    fun removesReservedInternalMarkerCharactersFromInput() {
        assertEquals("rawtext", TextNormalizer.normalize("raw\uE000text\uE001"))
    }
}
