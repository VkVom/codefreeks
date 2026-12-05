package com.derne.scamchecker.privacy

import com.derne.scamchecker.model.*
import com.derne.scamchecker.privacy.contract.ContractValidator

/** Independent, fail-closed last checkpoint before a redacted message is consumed downstream. */
object PrivacyGate {
    private data class Issued(override val message: RedactedMessage) : ApprovedMessage

    fun approve(candidate: CandidateMessage): GateResult {
        val findings = linkedMapOf<String, MutableList<Pair<IntRange, RedactionType>>>()
        fun scan(field: String, value: String?) {
            if (value == null) return
            val specs = listOf(
                Triple(RedactionType.PAN, Regex("\\b[A-Z]{5}[0-9]{4}[A-Z]\\b", RegexOption.IGNORE_CASE), ViolationCode.LEAK_PAN),
                Triple(RedactionType.AADHAAR, Regex("(?<![0-9])[2-9][0-9]{3}[ -]?[0-9]{4}[ -]?[0-9]{4}(?![0-9])"), ViolationCode.LEAK_AADHAAR),
                Triple(RedactionType.CARD_NO, Regex("(?<![0-9])[0-9](?:[ -]?[0-9]){12,18}(?![0-9])"), ViolationCode.LEAK_CARD_NO),
                Triple(RedactionType.OTP, Regex("(?i)(?:otp|one[- ]time password|verification code|security code)\\D{0,30}([0-9]{4,8})"), ViolationCode.LEAK_OTP),
                Triple(RedactionType.PIN, Regex("(?i)(?:upi\\s*)?pin\\D{0,20}([0-9]{4,6})"), ViolationCode.LEAK_PIN),
                Triple(RedactionType.CVV, Regex("(?i)(?:cvv|cvc)\\D{0,20}([0-9]{3,4})"), ViolationCode.LEAK_CVV),
                Triple(RedactionType.PASSWORD, Regex("(?i)(?:password|passwd|pwd)\\s*(?:is|[:= -])\\s*([^\\s]{4,})"), ViolationCode.LEAK_PASSWORD),
                Triple(RedactionType.ACCOUNT_NO, Regex("(?i)(?:account|acct|a/c)(?:\\s*(?:number|no))?\\D{0,20}([0-9]{9,18})"), ViolationCode.LEAK_ACCOUNT_NO)
            )
            specs.forEach { (type, regex, _) -> regex.findAll(value).forEach { match ->
                // EntityProtector emits Indian mobile numbers as +91 followed
                // by ten digits. That 12-digit string is not an Aadhaar value.
                if (field.startsWith("phone:") && type == RedactionType.AADHAAR &&
                    Regex("^\\+91[6-9][0-9]{9}$").matches(value)
                ) return@forEach
                val g = if (match.groups.size > 1) match.groups[1] else null
                val text = g?.value ?: match.value
                val range = g?.range ?: match.range
                val actualType = if (type == RedactionType.CARD_NO && !luhn(text.filter(Char::isDigit))) return@forEach else type
                if ("[${actualType.name}]" !in text) findings.getOrPut(field) { mutableListOf() }.add(range to actualType)
            } }
        }
        scan("bodyText", candidate.bodyText); scan("senderHint", candidate.senderHint)
        candidate.receivedAtHint?.let { scan("receivedAtHint.timeText", it.timeText); scan("receivedAtHint.dateLabel", it.dateLabel); scan("receivedAtHint.parsed", it.parsed) }
        candidate.extracted.urls.forEachIndexed { i, v -> scan("url:$i", v) }
        candidate.extracted.phones.forEachIndexed { i, v -> scan("phone:$i", v) }
        candidate.extracted.upiIds.forEachIndexed { i, v -> scan("upi:$i", v) }
        candidate.extracted.emails.forEachIndexed { i, v -> scan("email:$i", v) }
        candidate.extracted.mentionedTimes.forEachIndexed { i, v -> scan("time:$i", v) }
        val count = findings.values.sumOf { it.size }
        fun block(code: ViolationCode): GateResult.Blocked = GateResult.Blocked(GateReport(GateDecision.BLOCK, setOf(code), mapOf(code to 1), emptySet()))
        if (!ContractValidator.isValid(candidate)) return block(ViolationCode.SCHEMA_INVALID)
        if (count > 10) return block(ViolationCode.TOO_MANY_LEAKS)
        var body = candidate.bodyText
        val violations = linkedSetOf<ViolationCode>()
        val repaired = linkedSetOf<String>()
        val codeFor = mapOf(RedactionType.OTP to ViolationCode.LEAK_OTP, RedactionType.PIN to ViolationCode.LEAK_PIN, RedactionType.CVV to ViolationCode.LEAK_CVV, RedactionType.PASSWORD to ViolationCode.LEAK_PASSWORD, RedactionType.CARD_NO to ViolationCode.LEAK_CARD_NO, RedactionType.AADHAAR to ViolationCode.LEAK_AADHAAR, RedactionType.PAN to ViolationCode.LEAK_PAN, RedactionType.ACCOUNT_NO to ViolationCode.LEAK_ACCOUNT_NO)
        findings["bodyText"]?.sortedByDescending { it.first.first }?.forEach { (range, type) ->
            body = body.replaceRange(range, "[${type.name}]"); violations += codeFor.getValue(type); repaired += "bodyText"
        }
        // Sender and received-time hints are optional OCR metadata. A phone number
        // in a chat header can resemble an Aadhaar number, so discard a flagged
        // hint rather than rejecting an otherwise safe message or sending it.
        val unsafeSenderHint = findings.containsKey("senderHint")
        val unsafeReceivedAtHint = findings.keys.any { it.startsWith("receivedAtHint.") }
        findings.filterKeys { it != "bodyText" && !it.startsWith("receivedAtHint.") && it != "senderHint" }
            .takeIf { it.isNotEmpty() }?.let { return block(ViolationCode.REPAIR_UNSAFE) }
        if (unsafeSenderHint) repaired += "senderHint"
        if (unsafeReceivedAtHint) repaired += "receivedAtHint"
        if (!findings["bodyText"].isNullOrEmpty() && body == candidate.bodyText) return block(ViolationCode.REPAIR_UNSAFE)
        val computed = RedactionType.entries.mapNotNull { type ->
            val n = Regex("\\[${type.name}]").findAll(body).count()
            if (n > 0) Redaction(type, n) else null
        }
        val updated = candidate.copy(
            bodyText = body,
            senderHint = if (unsafeSenderHint) null else candidate.senderHint,
            receivedAtHint = if (unsafeReceivedAtHint) null else candidate.receivedAtHint,
            redactions = computed
        )
        val decision = if (count == 0 && candidate.redactions == computed) GateDecision.PASS else GateDecision.REPAIR
        val report = GateReport(decision, violations, violations.associateWith { 1 }, repaired)
        SafeLog.gate(report)
        return GateResult.Approved(Issued(updated), report)
    }

    private fun luhn(s: String): Boolean {
        if (s.length !in 13..19) return false
        val sum = s.reversed().mapIndexed { i, c -> var n = c.digitToInt(); if (i % 2 == 1) { n *= 2; if (n > 9) n -= 9 }; n }.sum()
        return sum % 10 == 0
    }
}
