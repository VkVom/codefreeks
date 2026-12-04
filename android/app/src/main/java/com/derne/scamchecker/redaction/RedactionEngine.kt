package com.derne.scamchecker.redaction

import com.derne.scamchecker.extract.EntityProtector
import com.derne.scamchecker.extract.TimePhrases
import com.derne.scamchecker.model.RedactionResult
import com.derne.scamchecker.text.TextNormalizer

object RedactionEngine {
    fun process(rawText: String): RedactionResult {
        val normalized = TextNormalizer.normalize(rawText)
        val mentionedTimes = TimePhrases.extract(normalized)
        val protected = EntityProtector.protect(normalized)
        val redacted = Redactor.redact(protected.text)

        return RedactionResult(
            redactedText = protected.restore(redacted.text),
            redactions = redacted.redactions,
            extracted = protected.extracted.copy(mentionedTimes = mentionedTimes)
        )
    }
}
