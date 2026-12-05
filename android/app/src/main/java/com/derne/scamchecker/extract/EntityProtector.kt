package com.derne.scamchecker.extract

import com.derne.scamchecker.model.Extracted

internal data class ProtectedText(
    val text: String,
    val extracted: Extracted,
    private val replacements: Map<String, String>
) {
    fun restore(value: String): String = replacements.entries.fold(value) { current, entry ->
        current.replace(entry.key, entry.value)
    }
}

internal object EntityProtector {
    private val postalCode = Regex(
        """(?i)(?:pin\s*code|pincode|zip|postal\s*code|पिन\s*कोड|डाक\s*कोड|ಪಿನ್\s*ಕೋಡ್|ಅಂಚೆ\s*ಕೋಡ್)\D{0,4}([0-9]{6})(?![0-9])"""
    )
    private val url = Regex("""(?i)(?:https?://|www\.)[\x21-\x7E]+""")
    private val email = Regex(
        """(?<![A-Za-z0-9.!#$%&'*+/=?^_`{|}~-])[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9-]+(?:\.[A-Za-z0-9-]+)+(?![A-Za-z0-9-])"""
    )
    private val upi = Regex(
        """(?<![A-Za-z0-9.!#$%&'*+/=?^_`{|}~-])[A-Za-z0-9._+-]+@[A-Za-z0-9-]+(?!\.[A-Za-z0-9-]+)(?![A-Za-z0-9-])"""
    )
    private val bareDomain = Regex(
        """(?<![A-Za-z0-9@.-])[a-z0-9](?:[a-z0-9-]*[a-z0-9])?(?:\.[a-z0-9](?:[a-z0-9-]*[a-z0-9])?)*\.(?:com|co\.in|in|net|org|xyz|top|info|online|site|link|click|club|app|me|ly|gl|cc|live|shop|vip|icu|buzz|biz|io|tk|ml|ga|cf|gq|sbs|cyou|work|store|tech|page|fun|one|loan|bond)(?:/[A-Za-z0-9._~%!$&'()*+,;=:@/-]*)?(?![A-Za-z0-9-])"""
    )
    private val phone = Regex(
        """(?<![A-Za-z0-9])(?:(?:\+91|0091|91|0)[ -]?)?([6-9][0-9]{4})[ -]?([0-9]{5})(?![0-9])"""
    )
    private val tollFree = Regex("""(?<![0-9])1800(?:[ -]?[0-9]){6,7}(?![0-9])""")
    private val accountKeyword = Regex("""(?i)(?<![\p{L}\p{N}])(?:a\s*/\s*c|account|acct|ac|खाता(?:\s+(?:संख्या|नंबर))?|खाते|ಖಾತೆ)(?![\p{L}\p{N}])""")
    private val aadhaarKeyword = Regex("""(?i)(?<![\p{L}\p{N}])(?:aadhaar|aadhar|uidai|uid|आधार|ಆಧಾರ್)(?![\p{L}\p{N}])""")
    private val queryValue = Regex("""([?&][^=&#\s]+)=([^&#\s]*)""")
    private val trailingUrlPunctuation = Regex("""[.,!?;:)}]+$""")

    fun protect(input: String): ProtectedText {
        val state = ProtectionState(input)

        state.protectCaptured(postalCode) { match -> match.groups[1]?.range }
        state.protect(url, ExtractedField.URLS) { raw ->
            val withoutTrailingPunctuation = trailingUrlPunctuation.replace(raw, "")
            val trailingPunctuation = raw.substring(withoutTrailingPunctuation.length)
            val masked = maskQueryValues(withoutTrailingPunctuation)
            (masked + trailingPunctuation) to absoluteUrl(masked)
        }
        state.protect(email, ExtractedField.EMAILS)
        state.protect(upi, ExtractedField.UPI_IDS)
        state.protect(bareDomain, ExtractedField.URLS) { raw ->
            val withoutTrailingPunctuation = trailingUrlPunctuation.replace(raw, "")
            val trailingPunctuation = raw.substring(withoutTrailingPunctuation.length)
            val masked = maskQueryValues(withoutTrailingPunctuation)
            (masked + trailingPunctuation) to absoluteUrl(masked)
        }

        val phoneMatches = phone.findAll(state.text).mapNotNull { match ->
            val sourceStart = state.sourceOffset(match.range.first)
            val contextStart = (sourceStart - 30).coerceAtLeast(0)
            val before = input.substring(contextStart, sourceStart)
            if (aadhaarKeyword.containsMatchIn(before) || accountKeyword.containsMatchIn(before.takeLast(20))) {
                return@mapNotNull null
            }
            val digits = (match.groups[1]?.value.orEmpty() + match.groups[2]?.value.orEmpty())
            Triple(match.range, state.text.substring(match.range.first, match.range.last + 1), "+91$digits")
        }.toList()
        state.protectRanges(phoneMatches, ExtractedField.PHONES)

        val tollFreeMatches = tollFree.findAll(state.text).map { match ->
            Triple(match.range, match.value, match.value.filter(Char::isDigit))
        }.toList()
        state.protectRanges(tollFreeMatches, ExtractedField.PHONES)

        return state.result()
    }

    private fun maskQueryValues(value: String): String = queryValue.replace(value) { match ->
        "${match.groupValues[1]}=[MASKED]"
    }

    private fun absoluteUrl(value: String): String = when {
        value.startsWith("https://", ignoreCase = true) -> "https://${value.substring(8)}"
        value.startsWith("http://", ignoreCase = true) -> "http://${value.substring(7)}"
        else -> "http://$value"
    }

    private enum class ExtractedField { URLS, PHONES, UPI_IDS, EMAILS }
    private class ProtectionState(initialText: String) {
        var text: String = initialText
            private set
        private var markerIndex = 0
        private val replacements = linkedMapOf<String, String>()
        private val sourceReplacements = linkedMapOf<String, String>()
        private val urls = mutableListOf<String>()
        private val phones = mutableListOf<String>()
        private val upiIds = mutableListOf<String>()
        private val emails = mutableListOf<String>()

        fun protect(regex: Regex, field: ExtractedField, transform: (String) -> Pair<String, String> = { it to it }) {
            val matches = regex.findAll(text).toList()
            protectRanges(matches.map { match ->
                val (displayValue, extractedValue) = transform(match.value)
                Triple(match.range, displayValue, extractedValue)
            }, field)
        }

        fun protectCaptured(regex: Regex, range: (MatchResult) -> IntRange?) {
            val matches = regex.findAll(text).mapNotNull { match ->
                range(match)?.let {
                    val value = text.substring(it.first, it.last + 1)
                    Triple(it, value, value)
                }
            }.toList()
            protectRanges(matches, null)
        }

        fun protectRanges(ranges: List<Triple<IntRange, String, String>>, field: ExtractedField?) {
            if (ranges.isEmpty()) return
            val source = text
            val builder = StringBuilder(source.length)
            var cursor = 0
            ranges.sortedBy { it.first.first }.forEach { (range, displayValue, extractedValue) ->
                if (range.first < cursor || range.last >= source.length) return@forEach
                builder.append(source, cursor, range.first)
                val marker = "\uE000m${markerIndex++}x\uE001"
                builder.append(marker)
                replacements[marker] = displayValue
                sourceReplacements[marker] = source.substring(range.first, range.last + 1)
                when (field) {
                    ExtractedField.URLS -> urls += extractedValue
                    ExtractedField.PHONES -> phones += extractedValue
                    ExtractedField.UPI_IDS -> upiIds += extractedValue
                    ExtractedField.EMAILS -> emails += extractedValue
                    null -> Unit
                }
                cursor = range.last + 1
            }
            builder.append(source, cursor, source.length)
            text = builder.toString()
        }

        fun sourceOffset(currentOffset: Int): Int = currentOffset + sourceReplacements.entries.sumOf { (marker, sourceValue) ->
            val markerStart = text.indexOf(marker)
            if (markerStart in 0 until currentOffset) sourceValue.length - marker.length else 0
        }

        fun result(): ProtectedText = ProtectedText(
            text = text,
            extracted = Extracted(
                urls = urls.distinct(),
                phones = phones.distinct(),
                upiIds = upiIds.distinct(),
                emails = emails.distinct()
            ),
            replacements = replacements.toMap()
        )
    }
}
