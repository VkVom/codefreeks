package com.derne.scamchecker.extract

object TimePhrases {
    private val patterns = listOf(
        Regex("""(?i)\b(?:within|in|after)\s+[0-9]+\s+(?:hours?|hrs?|minutes?|mins?|days?)\b"""),
        Regex("""(?i)\b(?:by|before|till|until)\s+[0-9]{1,2}(?::[0-9]{2})?\s*(?:a\.?m\.?|p\.?m\.?)\b(?:\s+(?:today|tonight|tomorrow))?"""),
        Regex("""(?i)\b(?:expires?|valid)\s+(?:in|for|till)\s+[0-9]+\s+(?:hours?|hrs?|minutes?|mins?|days?)\b"""),
        Regex("""(?i)\b(?:today|tonight|tomorrow)\b"""),
        Regex("""(?:[0-9]+\s+(?:घंटे|घंटों|मिनट|मिनटों|दिन|दिनों)\s*(?:में|बाद|के\s+भीतर|तक)|(?:अगले|के\s+भीतर)\s+[0-9]+\s+(?:घंटे|घंटों|मिनट|मिनटों|दिन|दिनों)|(?:आज\s+रात|आज|कल))""")
    )

    fun extract(text: String): List<String> {
        val candidates = patterns.flatMap { pattern -> pattern.findAll(text).map { match -> match.range to match.value }.toList() }
            .sortedWith(compareBy<Pair<IntRange, String>> { it.first.first }.thenByDescending { it.second.length })

        val accepted = mutableListOf<Pair<IntRange, String>>()
        candidates.forEach { candidate ->
            val overlaps = accepted.filter { existing ->
                candidate.first.first <= existing.first.last && existing.first.first <= candidate.first.last
            }
            if (overlaps.isEmpty()) {
                accepted += candidate
            } else if (overlaps.all { candidate.second.length > it.second.length }) {
                accepted.removeAll(overlaps.toSet())
                accepted += candidate
            }
        }

        return accepted.sortedBy { it.first.first }
            .map { it.second }
            .distinctBy { it.lowercase() }
    }
}
