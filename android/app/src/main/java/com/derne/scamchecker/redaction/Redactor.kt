package com.derne.scamchecker.redaction

import com.derne.scamchecker.model.Redaction
import com.derne.scamchecker.model.RedactionType

internal data class RedactedText(
    val text: String,
    val redactions: List<Redaction>
)

internal object Redactor {
    private data class Hit(val start: Int, val endExclusive: Int, val type: RedactionType)
    private data class KeywordHit(val start: Int, val endExclusive: Int, val type: RedactionType, val window: Int)

    private val groupedCard = Regex(
        """(?<![A-Za-z0-9])(?:[0-9]{4}[ -]+[0-9]{4}[ -]+[0-9]{4}[ -]+[0-9]{4}|[0-9]{4}[ -]+[0-9]{6}[ -]+[0-9]{5})(?![A-Za-z0-9])"""
    )
    private val plainCard = Regex("""(?<![0-9])[0-9]{13,19}(?![0-9])""")
    private val aadhaar = Regex("""(?<![A-Za-z0-9])(?:[2-9][0-9]{11}|[2-9][0-9]{3}[ -][0-9]{4}[ -][0-9]{4})(?![A-Za-z0-9])""")
    private val pan = Regex("""(?<![A-Za-z0-9])[A-Za-z]{5}[0-9OolI]{4}[A-Za-z](?![A-Za-z0-9])""")
    private val accountNumber = Regex("""(?<![A-Za-z0-9])[0-9](?:[ -]?[0-9]){8,17}(?![A-Za-z0-9])""")
    private val secretCandidate = Regex("""(?<![A-Za-z0-9])(?:[0-9]{2,4}[ -][0-9]{2,4}|[0-9]{3,8})(?![A-Za-z0-9])""")
    private val passwordValue = Regex(
        """(?i)(?<![\p{L}\p{N}])(?:password|pwd|पासवर्ड|ಗುಪ್ತಪದ)(?![\p{L}\p{N}])\s*(?::|=|-|\bis\b)\s*([^\s,;.!?]+)"""
    )
    private val longDigits = Regex("""(?<![A-Za-z0-9])[0-9]{9,}(?![A-Za-z0-9])""")
    private val groupedDigits = Regex("""(?<![A-Za-z0-9])[0-9]{3,6}(?:[ -]+[0-9]{3,6})+(?![A-Za-z0-9])""")
    private val date = Regex("""(?<![0-9])(?:[0-9]{1,2}/[0-9]{1,2}/[0-9]{2,4}|[0-9]{4}-[0-9]{2}-[0-9]{2})(?![0-9])""")
    private val amountBefore = Regex("""(?i)(?:\b(?:rs\.?|inr|rupees?|amount)\s*|[$₹]\s*)$""")
    // ICU (Android) rejects a quantifier on a word-boundary assertion; keep the
    // boundary only on the word alternative, not on the whole group.
    private val amountAfter = Regex("""(?i)^\s*(?:/-|%|rupees?\b)""")
    private val stopPasswords = setOf("required", "expired", "incorrect", "reset", "invalid", "forgot", "optional")

    fun redact(input: String): RedactedText {
        val hits = mutableListOf<Hit>()
        val occupied = BooleanArray(input.length)

        fun accept(range: IntRange, type: RedactionType) {
            if (range.first < 0 || range.last >= input.length || range.isEmpty()) return
            if ((range.first..range.last).any { occupied[it] }) return
            for (index in range.first..range.last) occupied[index] = true
            hits += Hit(range.first, range.last + 1, type)
        }

        groupedCard.findAll(input).forEach { accept(it.range, RedactionType.CARD_NO) }

        plainCard.findAll(input).forEach { match ->
            val digits = match.value
            if (Checksums.luhn(digits) || nearKeyword(input, match.range, Keywords.card, 40, 40)) {
                accept(match.range, RedactionType.CARD_NO)
            }
        }

        aadhaar.findAll(input).forEach { match ->
            val digits = match.value.filter(Char::isDigit)
            val type = if (Checksums.verhoeff(digits) || nearKeyword(input, match.range, Keywords.aadhaar, 40, 40)) {
                RedactionType.AADHAAR
            } else {
                RedactionType.ID_NUMBER
            }
            accept(match.range, type)
        }

        pan.findAll(input).forEach { match ->
            if (match.value.count(Char::isDigit) >= 2) accept(match.range, RedactionType.PAN)
        }

        accountNumber.findAll(input).forEach { match ->
            if (nearKeyword(input, match.range, Keywords.account, before = 40, after = 25)) {
                accept(match.range, RedactionType.ACCOUNT_NO)
            }
        }

        val keywordHits = listOf(
            RedactionType.CVV to Keywords.cvv,
            RedactionType.OTP to Keywords.otp,
            RedactionType.PIN to Keywords.pin
        ).flatMap { (type, regex) ->
            regex.findAll(input).map { match ->
                KeywordHit(
                    start = match.range.first,
                    endExclusive = match.range.last + 1,
                    type = type,
                    window = when (type) {
                        RedactionType.CVV -> 30
                        RedactionType.OTP -> 80
                        RedactionType.PIN -> 40
                        else -> 0
                    }
                )
            }.toList()
        }
        val dates = date.findAll(input).map { it.range }.toList()

        secretCandidate.findAll(input).forEach { candidate ->
            val digits = candidate.value.count(Char::isDigit)
            if (digits !in 3..8 || looksLikeAmount(input, candidate.range) || dates.any { overlaps(it, candidate.range) }) return@forEach
            val nearest = keywordHits.asSequence()
                .mapNotNull { keyword ->
                    val distance = when {
                        keyword.endExclusive <= candidate.range.first -> candidate.range.first - keyword.endExclusive
                        candidate.range.last < keyword.start -> keyword.start - candidate.range.last - 1
                        else -> -1
                    }
                    if (distance >= 0 && distance <= keyword.window && secretLengthAllowed(keyword.type, digits)) {
                        keyword to distance
                    } else {
                        null
                    }
                }
                .minWithOrNull(compareBy<Pair<KeywordHit, Int>> { it.second }.thenBy { secretPriority(it.first.type) })
            if (nearest != null) accept(candidate.range, nearest.first.type)
        }

        passwordValue.findAll(input).forEach { match ->
            val value = match.groups[1] ?: return@forEach
            if (value.value.length >= 3 && value.value.lowercase() !in stopPasswords) {
                accept(value.range, RedactionType.PASSWORD)
            }
        }

        longDigits.findAll(input).forEach { accept(it.range, RedactionType.ID_NUMBER) }
        groupedDigits.findAll(input).forEach { match ->
            if (match.value.count(Char::isDigit) >= 10) accept(match.range, RedactionType.ID_NUMBER)
        }

        if (hits.isEmpty()) return RedactedText(input, emptyList())

        val orderedHits = hits.sortedBy { it.start }
        val output = StringBuilder(input.length)
        val counts = linkedMapOf<RedactionType, Int>()
        var cursor = 0
        orderedHits.forEach { hit ->
            output.append(input, cursor, hit.start)
            output.append('[').append(hit.type.name).append(']')
            counts[hit.type] = (counts[hit.type] ?: 0) + 1
            cursor = hit.endExclusive
        }
        output.append(input, cursor, input.length)

        return RedactedText(
            text = output.toString(),
            redactions = counts.map { (type, count) -> Redaction(type, count) }
        )
    }

    private fun secretPriority(type: RedactionType): Int = when (type) {
        RedactionType.CVV -> 0
        RedactionType.OTP -> 1
        RedactionType.PIN -> 2
        else -> 3
    }

    private fun secretLengthAllowed(type: RedactionType, digits: Int): Boolean = when (type) {
        RedactionType.CVV -> digits in 3..4
        RedactionType.OTP -> digits in 4..8
        RedactionType.PIN -> digits in 4..6
        else -> false
    }

    private fun nearKeyword(
        text: String,
        candidate: IntRange,
        keyword: Regex,
        before: Int,
        after: Int
    ): Boolean = keyword.findAll(text).any { match ->
        val distance = when {
            match.range.last < candidate.first -> candidate.first - match.range.last - 1
            candidate.last < match.range.first -> match.range.first - candidate.last - 1
            else -> 0
        }
        distance <= if (match.range.last < candidate.first) before else after
    }

    private fun looksLikeAmount(text: String, range: IntRange): Boolean {
        val prefix = text.substring((range.first - 24).coerceAtLeast(0), range.first)
        val suffix = text.substring(range.last + 1, (range.last + 18).coerceAtMost(text.length))
        return amountBefore.containsMatchIn(prefix) || amountAfter.containsMatchIn(suffix)
    }

    private fun overlaps(left: IntRange, right: IntRange): Boolean =
        left.first <= right.last && right.first <= left.last
}
