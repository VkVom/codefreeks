package com.derne.scamchecker.redaction

import java.util.Random
import com.derne.scamchecker.model.RedactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RedactionEngineTest {
    private data class Case(val input: String, val expected: String)

    @Test
    fun redactsTheSpecifiedExamplesAndKeepsBenignValues() {
        val cases = listOf(
            Case("Your OTP is 482913. Do not share it.", "Your OTP is [OTP]. Do not share it."),
            Case("482913 is your OTP for txn of Rs 5000 at ACME", "[OTP] is your OTP for txn of Rs 5000 at ACME"),
            Case("Share OTP 482913 now or visit http://sbi-kyc.xyz/verify", "Share OTP [OTP] now or visit http://sbi-kyc.xyz/verify"),
            Case("OTP: 482 913", "OTP: [OTP]"),
            Case("Your OTP is 48291l", "Your OTP is [OTP]"),
            Case("OTP ४८२९१३", "OTP [OTP]"),
            Case("OTP ೪೮೨೯೧೩", "OTP [OTP]"),
            Case("ओटीपी ४८२९१३ वैध है", "ओटीपी [OTP] वैध है"),
            Case("OTP 482913 valid till 04/12/2026", "OTP [OTP] valid till 04/12/2026"),
            Case("Enter CVV 123 and PIN 4321", "Enter CVV [CVV] and PIN [PIN]"),
            Case("Your password is Abc@1234", "Your password is [PASSWORD]"),
            Case("Password is required", "Password is required"),
            Case("Card 4111 1111 1111 1111 used", "Card [CARD_NO] used"),
            Case("5555555555554444", "[CARD_NO]"),
            Case("Card 3782 822463 10005", "Card [CARD_NO]"),
            Case("Aadhaar 5823 4619 0738", "Aadhaar [AADHAAR]"),
            Case("Ref 582346190739", "Ref [ID_NUMBER]"),
            Case("PAN ABCDE1234F", "PAN [PAN]"),
            Case("A/c no 123456789012 credited", "A/c no [ACCOUNT_NO] credited"),
            Case("A/c 9876543210", "A/c [ACCOUNT_NO]"),
            Case("a/c XXXXXX1234 debited Rs 500", "a/c XXXXXX1234 debited Rs 500"),
            Case("Call +91 98765 43210 now", "Call +91 98765 43210 now"),
            Case("Call 919876543210", "Call 919876543210"),
            Case("Pin code 560001", "Pin code 560001"),
            Case("http://x.xyz/login?id=123&t=abc", "http://x.xyz/login?id=[MASKED]&t=[MASKED]"),
            Case("Pay to rahul@ybl or mail help@example.com", "Pay to rahul@ybl or mail help@example.com"),
            Case("Pay within 2 hours or account blocked today", "Pay within 2 hours or account blocked today"),
            Case("Hi, meeting at 10:30? Order #1234 ships Monday.", "Hi, meeting at 10:30? Order #1234 ships Monday."),
            Case("OTP 123456. Resend OTP 654321", "OTP [OTP]. Resend OTP [OTP]")
        )

        cases.forEachIndexed { index, case ->
            val result = RedactionEngine.process(case.input)
            assertEquals("case ${index + 1}", case.expected, result.redactedText)
            assertEquals("case ${index + 1} must be idempotent", result.redactedText, RedactionEngine.process(result.redactedText).redactedText)
        }
    }

    @Test
    fun extractsAndNormalizesKeptEntities() {
        val phoneResult = RedactionEngine.process("Call +91 98765 43210 now")
        assertEquals(listOf("+919876543210"), phoneResult.extracted.phones)

        val barePhoneResult = RedactionEngine.process("Call 919876543210")
        assertEquals(listOf("+919876543210"), barePhoneResult.extracted.phones)

        val postalResult = RedactionEngine.process("Pin code 560001")
        assertTrue(postalResult.extracted.phones.isEmpty())

        val addressResult = RedactionEngine.process("Pay to rahul@ybl or mail help@example.com")
        assertEquals(listOf("rahul@ybl"), addressResult.extracted.upiIds)
        assertEquals(listOf("help@example.com"), addressResult.extracted.emails)

        val urlResult = RedactionEngine.process("http://x.xyz/login?id=123&t=abc")
        assertEquals(listOf("http://x.xyz/login?id=[MASKED]&t=[MASKED]"), urlResult.extracted.urls)
    }

    @Test
    fun protectsPostalCodesAndRecognizesOnlyLowercaseBareDomains() {
        val hindiPostal = RedactionEngine.process("पिन कोड ५६०००१")
        assertEquals("पिन कोड 560001", hindiPostal.redactedText)
        assertTrue(hindiPostal.extracted.phones.isEmpty())

        val kannadaPostal = RedactionEngine.process("ಪಿನ್ ಕೋಡ್ ೫೬೦೦೦೧")
        assertEquals("ಪಿನ್ ಕೋಡ್ 560001", kannadaPostal.redactedText)
        assertTrue(kannadaPostal.extracted.phones.isEmpty())

        val lowercase = RedactionEngine.process("Visit blocked.click now")
        assertEquals(listOf("http://blocked.click"), lowercase.extracted.urls)

        val uppercase = RedactionEngine.process("Visit blocked.Click now")
        assertTrue(uppercase.extracted.urls.isEmpty())
    }

    @Test
    fun masksUrlValuesButPreservesTrailingPunctuationAndSeparatesAddressTypes() {
        val result = RedactionEngine.process("Open http://x.xyz/path?token=123, then email help@example.com. Pay rahul@ybl.")
        assertEquals(
            "Open http://x.xyz/path?token=[MASKED], then email help@example.com. Pay rahul@ybl.",
            result.redactedText
        )
        assertEquals(listOf("http://x.xyz/path?token=[MASKED]"), result.extracted.urls)
        assertEquals(listOf("help@example.com"), result.extracted.emails)
        assertEquals(listOf("rahul@ybl"), result.extracted.upiIds)
    }

    @Test
    fun protectsMobilePrefixesAndTollFreeNumbersWithoutChangingTheirDisplay() {
        val input = "Call 0091 98765-43210, 098765 43210 or 1800 123 4567"
        val result = RedactionEngine.process(input)
        assertEquals(input, result.redactedText)
        assertEquals(listOf("+919876543210", "18001234567"), result.extracted.phones)
    }

    @Test
    fun entityMarkersDoNotChangeAccountKeywordDistanceForPhoneDetection() {
        val longPath = "x".repeat(60)
        val input = "account https://example.com/$longPath 98765 43210"
        val result = RedactionEngine.process(input)
        assertEquals(input, result.redactedText)
        assertEquals(listOf("+919876543210"), result.extracted.phones)
    }

    @Test
    fun appliesIdentifierFallbacksAndCardKeywordOverride() {
        assertEquals("Card [CARD_NO]", RedactionEngine.process("Card 4111111111111112").redactedText)
        assertEquals("Ref [ID_NUMBER]", RedactionEngine.process("Ref 123 456 7890").redactedText)
        assertEquals("Ref [ID_NUMBER]", RedactionEngine.process("Ref 582346190739").redactedText)
    }

    @Test
    fun extractsMentionedDeadlinesInOrderWithoutDuplicates() {
        val result = RedactionEngine.process("Pay within 2 hours or account blocked today; valid till 6 PM")
        assertEquals(listOf("within 2 hours", "today", "till 6 PM"), result.extracted.mentionedTimes)
    }

    @Test
    fun givesNearestKeywordPriorityAndDoesNotHideAmountsAfterValues() {
        assertEquals("CVV [CVV] PIN", RedactionEngine.process("CVV 1234 PIN").redactedText)
        assertEquals("OTP [OTP] PIN", RedactionEngine.process("OTP 1234 PIN").redactedText)
        assertEquals(
            "OTP [OTP] and fee 5000/-; tax 6000%; balance 7000 rupees",
            RedactionEngine.process("OTP 482913 and fee 5000/-; tax 6000%; balance 7000 rupees").redactedText
        )
    }

    @Test
    fun redactionCountsAggregateByType() {
        val result = RedactionEngine.process("OTP 123456. Resend OTP 654321")
        assertEquals(1, result.redactions.size)
        assertEquals("OTP", result.redactions.single().type.name)
        assertEquals(2, result.redactions.single().count)
    }

    @Test
    fun assignsClosestSecretKeywordToEachValue() {
        val result = RedactionEngine.process("Enter CVV 123 and PIN 4321")
        assertEquals(listOf(RedactionType.CVV, RedactionType.PIN), result.redactions.map { it.type })
        assertEquals("Enter CVV [CVV] and PIN [PIN]", result.redactedText)
    }

    @Test
    fun seededLeakTestCoversBeforeAfterAmountsDatesLinksAndHindiDigits() {
        val random = Random(0x5CA4L)
        val templates = listOf<(String) -> String>(
            { "${it} is your OTP" },
            { "Your OTP is $it" },
            { "Share verification code $it now" },
            { "Transaction OTP $it for Rs 5000" },
            { "Your OTP is $it valid till 04/12/2026" },
            { "Your OTP $it expires today; visit https://account-check.xyz/verify" },
            { "कृपया OTP $it साझा न करें" },
            { "हिंदी संदेश: $it आपका OTP है" }
        )

        repeat(50) {
            templates.forEach { template ->
                val length = 4 + random.nextInt(5)
                val number = buildString(length) {
                    repeat(length) { append(random.nextInt(10)) }
                }
                val output = RedactionEngine.process(template(number)).redactedText
                assertFalse("Sensitive value leaked: $number in $output", output.contains(number))
                assertEquals(output, RedactionEngine.process(output).redactedText)
            }
        }
    }
}
