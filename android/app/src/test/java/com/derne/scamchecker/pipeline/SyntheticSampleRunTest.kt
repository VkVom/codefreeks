package com.derne.scamchecker.pipeline

import com.derne.scamchecker.capture.SyntheticSampleSet
import com.derne.scamchecker.model.Box
import com.derne.scamchecker.model.OcrBlock
import com.derne.scamchecker.ocr.OcrResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyntheticSampleRunTest {
    @Test fun twentySyntheticEnglishAndHindiSamplesHaveNoExpectedCredentialLeaks() {
        val samples = SyntheticSampleSet.all
        assertEquals(20, samples.size)
        assertEquals(10, samples.count { it.languageCode == "en" })
        assertEquals(10, samples.count { it.languageCode == "hi" })
        assertEquals(10, samples.count { it.category == "Scam" })
        assertEquals(10, samples.count { it.category == "Genuine" })

        samples.forEachIndexed { index, sample ->
            val message = ScanPipeline.process(
                OcrResult(
                    blocks = listOf(
                        OcrBlock("VM-SYNTHETIC", Box(24, 30, 260, 58), .99f),
                        OcrBlock(sample.text, Box(24, 150, 1040, 420), .95f)
                    ),
                    language = sample.languageCode,
                    averageConfidence = .95f,
                    containsKannada = false
                ),
                imageWidth = 1080,
                imageHeight = 2400,
                timestamp = "2026-12-04T12:00:00+05:30"
            )

            assertEquals("sample ${index + 1} sender", "VM-SYNTHETIC", message.senderHint)
            assertEquals("sample ${index + 1} language", sample.languageCode, message.ocrLanguage)
            sample.secrets.forEach { (secret, placeholder) ->
                assertFalse("sample ${index + 1} leaked a fixture credential", message.bodyText.contains(secret))
                assertTrue("sample ${index + 1} missed $placeholder", message.bodyText.contains(placeholder))
            }
            val extractedAndVisible = buildList {
                add(message.bodyText)
                addAll(message.extracted.urls)
                addAll(message.extracted.phones)
                addAll(message.extracted.upiIds)
                addAll(message.extracted.emails)
                addAll(message.extracted.mentionedTimes)
            }.joinToString("\n")
            sample.preserved.forEach { value ->
                assertTrue("sample ${index + 1} lost a benign value", extractedAndVisible.contains(value))
            }
        }
    }
}
