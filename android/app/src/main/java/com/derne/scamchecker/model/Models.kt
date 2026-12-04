package com.derne.scamchecker.model

data class Box(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
)

data class OcrBlock(
    val text: String,
    val box: Box,
    val confidence: Float? = null
)

enum class RedactionType {
    OTP,
    PIN,
    CVV,
    PASSWORD,
    CARD_NO,
    AADHAAR,
    ID_NUMBER,
    PAN,
    ACCOUNT_NO
}

data class Redaction(
    val type: RedactionType,
    val count: Int
)

data class Extracted(
    val urls: List<String> = emptyList(),
    val phones: List<String> = emptyList(),
    val upiIds: List<String> = emptyList(),
    val emails: List<String> = emptyList(),
    val mentionedTimes: List<String> = emptyList()
)

data class ReceivedAtHint(
    val timeText: String?,
    val dateLabel: String?,
    val parsed: String?
)

data class RedactedMessage(
    val schemaVersion: Int = 1,
    val bodyText: String,
    val senderHint: String?,
    val receivedAtHint: ReceivedAtHint?,
    val redactions: List<Redaction>,
    val extracted: Extracted,
    val ocrLanguage: String,
    val ocrConfidence: Double?,
    val timestamp: String
)

data class RedactionResult(
    val redactedText: String,
    val redactions: List<Redaction>,
    val extracted: Extracted
)
