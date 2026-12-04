package com.derne.scamchecker.pipeline

import com.derne.scamchecker.model.Extracted
import com.derne.scamchecker.model.ReceivedAtHint
import com.derne.scamchecker.model.RedactedMessage
import com.derne.scamchecker.model.Redaction
import com.derne.scamchecker.model.RedactionType
import org.junit.Assert.assertEquals
import org.junit.Test

class RedactedMessageJsonTest {
    @Test
    fun serializesSbiExampleExactlyAsContractV1() {
        val message = RedactedMessage(
            bodyText = "SBI: Your account will be blocked today. Share OTP [OTP] now or visit http://sbi-kyc.xyz/verify",
            senderHint = "VM-SBIINB",
            receivedAtHint = ReceivedAtHint("10:32 AM", "Yesterday", null),
            redactions = listOf(Redaction(RedactionType.OTP, 1)),
            extracted = Extracted(
                urls = listOf("http://sbi-kyc.xyz/verify"),
                mentionedTimes = listOf("today")
            ),
            ocrLanguage = "en",
            ocrConfidence = 0.94,
            timestamp = "2026-12-04T13:10:00+05:30"
        )

        val expected = """{"schemaVersion":1,"bodyText":"SBI: Your account will be blocked today. Share OTP [OTP] now or visit http://sbi-kyc.xyz/verify","senderHint":"VM-SBIINB","receivedAtHint":{"timeText":"10:32 AM","dateLabel":"Yesterday","parsed":null},"redactions":[{"type":"OTP","count":1}],"extracted":{"urls":["http://sbi-kyc.xyz/verify"],"phones":[],"upiIds":[],"emails":[],"mentionedTimes":["today"]},"ocrLanguage":"en","ocrConfidence":0.94,"timestamp":"2026-12-04T13:10:00+05:30"}"""

        assertEquals(expected, RedactedMessageJson.serialize(message))
    }
}
