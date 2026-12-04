package com.derne.scamchecker.pipeline

import com.derne.scamchecker.layout.ScreenLayoutSplitter
import com.derne.scamchecker.model.RedactedMessage
import com.derne.scamchecker.ocr.OcrResult
import com.derne.scamchecker.redaction.RedactionEngine
import java.time.OffsetDateTime

object ScanPipeline {
    fun process(
        ocr: OcrResult,
        imageWidth: Int,
        imageHeight: Int,
        timestamp: String = OffsetDateTime.now().toString()
    ): RedactedMessage {
        val split = ScreenLayoutSplitter.split(ocr.blocks, imageWidth, imageHeight)
        val redacted = RedactionEngine.process(split.bodyText)
        return RedactedMessage(
            bodyText = redacted.redactedText,
            senderHint = split.senderHint,
            receivedAtHint = split.receivedAtHint,
            redactions = redacted.redactions,
            extracted = redacted.extracted,
            ocrLanguage = ocr.language,
            ocrConfidence = ocr.averageConfidence?.toDouble(),
            timestamp = timestamp
        )
    }
}
