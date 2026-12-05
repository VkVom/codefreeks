package com.derne.scamchecker.model

data class ReceivedAtHint(val timeText: String?, val dateLabel: String?, val parsed: String?)
data class Redaction(val type: RedactionType, val count: Int)
data class Extracted(
    val urls: List<String> = emptyList(),
    val phones: List<String> = emptyList(),
    val upiIds: List<String> = emptyList(),
    val emails: List<String> = emptyList(),
    val mentionedTimes: List<String> = emptyList()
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
) {
    override fun toString() = "RedactedMessage(bodyLength=${bodyText.length}, urls=${extracted.urls.size}, redactions=${redactions.size})"
}

typealias CandidateMessage = RedactedMessage
