package com.derne.scamchecker.capture

enum class CaptureOutcome {
    CAPTURE_BLOCKED,
    CAPTURE_TIMEOUT,
    CAPTURE_ERROR,
    OCR_COMPLETE,
    SERVER_ANALYSIS_COMPLETE,
    SERVER_ANALYSIS_ERROR,
    PRIVACY_BLOCKED,
    NO_TEXT_FOUND,
    OCR_ERROR,
    SESSION_READY,
    SESSION_ENDED
}

/** Holds one ephemeral debug OCR result; it is never serialized, logged, or persisted. */
internal data class OcrDebugResult(
    val message: com.derne.scamchecker.model.RedactedMessage,
    val language: String,
    val confidence: Float?,
    val blockCount: Int,
    val captureToOcrMs: Long,
    val ocrMs: Long,
    val containsKannada: Boolean
)

internal object OcrDebugStore {
    @Volatile
    private var result: OcrDebugResult? = null

    @Synchronized
    fun publish(value: OcrDebugResult) {
        result = value
    }

    @Synchronized
    fun take(): OcrDebugResult? = result.also { result = null }
}
