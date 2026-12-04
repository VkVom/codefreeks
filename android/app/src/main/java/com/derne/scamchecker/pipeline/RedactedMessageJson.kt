package com.derne.scamchecker.pipeline

import com.derne.scamchecker.model.RedactedMessage
import org.json.JSONObject

/** Serializes only the already-redacted v1 payload, in the documented contract field order. */
object RedactedMessageJson {
    fun serialize(message: RedactedMessage): String = buildString {
        append('{')
        field("schemaVersion", message.schemaVersion.toString())
        field("bodyText", JSONObject.quote(message.bodyText))
        field("senderHint", message.senderHint?.let(JSONObject::quote) ?: "null")
        field("receivedAtHint", message.receivedAtHint?.let { hint ->
            "{\"timeText\":${hint.timeText?.let(JSONObject::quote) ?: "null"}," +
                "\"dateLabel\":${hint.dateLabel?.let(JSONObject::quote) ?: "null"}," +
                "\"parsed\":${hint.parsed?.let(JSONObject::quote) ?: "null"}}"
        } ?: "null")
        field("redactions", message.redactions.joinToString(prefix = "[", postfix = "]") { redaction ->
            "{\"type\":${JSONObject.quote(redaction.type.name)},\"count\":${redaction.count}}"
        })

        val extracted = message.extracted
        field("extracted", "{" + listOf(
            "\"urls\":${stringArray(extracted.urls)}",
            "\"phones\":${stringArray(extracted.phones)}",
            "\"upiIds\":${stringArray(extracted.upiIds)}",
            "\"emails\":${stringArray(extracted.emails)}",
            "\"mentionedTimes\":${stringArray(extracted.mentionedTimes)}"
        ).joinToString(",") + "}")
        field("ocrLanguage", JSONObject.quote(message.ocrLanguage))
        field("ocrConfidence", message.ocrConfidence?.toString() ?: "null")
        field("timestamp", JSONObject.quote(message.timestamp))
        append('}')
    }

    private fun StringBuilder.field(name: String, encodedValue: String) {
        if (length > 1) append(',')
        append(JSONObject.quote(name)).append(':').append(encodedValue)
    }

    private fun stringArray(values: List<String>): String =
        values.joinToString(prefix = "[", postfix = "]") { JSONObject.quote(it) }
}
