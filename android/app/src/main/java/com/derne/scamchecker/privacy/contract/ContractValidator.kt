package com.derne.scamchecker.privacy.contract

import com.derne.scamchecker.model.RedactedMessage

/** Structural checks for the schema-v1 data class. Returns false without exposing input values. */
object ContractValidator {
    fun isValid(value: RedactedMessage): Boolean = value.schemaVersion == 1 &&
        value.ocrLanguage in setOf("en", "hi", "mixed", "unknown") &&
        (value.ocrConfidence == null || value.ocrConfidence in 0.0..1.0) &&
        value.redactions.all { it.count >= 1 } &&
        value.extracted.let { fields -> fields.urls.all { it.startsWith("https://") || it.startsWith("http://") } }
}
