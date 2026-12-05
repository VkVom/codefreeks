package com.derne.scamchecker.privacy

import com.derne.scamchecker.model.Extracted
import com.derne.scamchecker.model.RedactedMessage
import com.derne.scamchecker.model.Redaction
import com.derne.scamchecker.model.RedactionType
import com.derne.scamchecker.redaction.RedactionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivacyGateOtpTest {
    @Test
    fun repairsAndApprovesPlainOtpMessage() {
        val result = PrivacyGate.approve(message("Your verification code is 482913"))

        assertTrue(result is GateResult.Approved)
        assertEquals("Your verification code is [OTP]", (result as GateResult.Approved).message.message.bodyText)
    }

    @Test
    fun approvesOtpMessageWithExtractedIndianMobileNumber() {
        val candidate = message("Your OTP is [OTP]").copy(
            redactions = listOf(Redaction(RedactionType.OTP, 1)),
            extracted = Extracted(phones = listOf("+919876543210"))
        )

        assertTrue(PrivacyGate.approve(candidate) is GateResult.Approved)
    }

    @Test
    fun approvesOtpMessageWithBareWebsiteAfterUrlNormalization() {
        val redacted = RedactionEngine.process("Your OTP is 482913. Visit bank.in")
        val candidate = message(redacted.redactedText).copy(
            redactions = redacted.redactions,
            extracted = redacted.extracted
        )

        assertEquals(listOf("http://bank.in"), candidate.extracted.urls)
        assertTrue(PrivacyGate.approve(candidate) is GateResult.Approved)
    }

    private fun message(body: String) = RedactedMessage(
        bodyText = body,
        senderHint = "VM-BANK",
        receivedAtHint = null,
        redactions = emptyList(),
        extracted = Extracted(),
        ocrLanguage = "en",
        ocrConfidence = .95,
        timestamp = "2026-12-05T00:00:00Z"
    )
}
