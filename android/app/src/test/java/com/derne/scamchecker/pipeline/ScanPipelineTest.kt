package com.derne.scamchecker.pipeline

import com.derne.scamchecker.model.Box
import com.derne.scamchecker.model.OcrBlock
import com.derne.scamchecker.ocr.OcrResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanPipelineTest {
    @Test fun producesRedactedMessageFromOcrBlocks() {
        val message = ScanPipeline.process(
            OcrResult(listOf(
                OcrBlock("SBI", Box(10, 20, 120, 50), .9f),
                OcrBlock("Your OTP is 482913. Visit http://sbi-kyc.xyz/verify", Box(10, 200, 460, 250), .9f),
                OcrBlock("10:32 AM", Box(400, 300, 490, 330), .9f)
            ), "en", .9f, false), 500, 1000, "2026-12-04T10:00:00Z"
        )
        assertEquals("SBI", message.senderHint)
        assertTrue(message.bodyText.contains("[OTP]"))
        assertTrue(message.bodyText.contains("http://sbi-kyc.xyz/verify"))
        assertEquals("10:32 AM", message.receivedAtHint?.timeText)
        assertEquals(1, message.redactions.single().count)
        assertEquals("en", message.ocrLanguage)
    }
}
