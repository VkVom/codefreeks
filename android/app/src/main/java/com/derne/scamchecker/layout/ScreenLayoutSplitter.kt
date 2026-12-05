package com.derne.scamchecker.layout

import com.derne.scamchecker.model.OcrBlock
import com.derne.scamchecker.model.ReceivedAtHint

data class SplitScreenText(
    val senderHint: String?,
    val bodyText: String,
    val receivedAtHint: ReceivedAtHint?
)

/** Geometry-only heuristics: uncertain headers and received dates are left null. */
object ScreenLayoutSplitter {
    private val timePattern = Regex("(?i)^(?:[0-1]?\\d|2[0-3]):[0-5]\\d(?:\\s*[ap]\\.?m\\.?)?$|^(?:0?[1-9]|1[0-2])\\s*[ap]\\.?m\\.?$")
    private val datePattern = Regex("(?i)^(?:today|yesterday|\\d{1,2}[/-]\\d{1,2}(?:[/-]\\d{2,4})?|[a-z]{3,9}\\s+\\d{1,2})$")
    private val emailPattern = Regex("[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}", RegexOption.IGNORE_CASE)
    private val fromPattern = Regex("(?i)^from\\s*:\\s*(.*)$")
    private val appChromeLabels = setOf("inbox", "search", "chats", "whatsapp", "messages", "gmail", "mail", "sms", "sent", "starred", "reply", "message")

    fun split(blocks: List<OcrBlock>, width: Int, height: Int): SplitScreenText {
        if (blocks.isEmpty() || width <= 0 || height <= 0) return SplitScreenText(null, "", null)
        val ordered = blocks.filter { it.text.isNotBlank() }
            .sortedWith(compareBy<OcrBlock> { it.box.top }.thenBy { it.box.left })
        // Keep all recognized message lines, including bubbles near the bottom
        // of the screen. Known app chrome is filtered explicitly below.
        val content = ordered
        val headerCandidate = content.firstOrNull { block ->
            block.box.top < height * HEADER_END && isHeaderCandidate(block.text)
        }
        // Email clients often omit sender metadata from the OCR geometry. Only infer a
        // hint from an explicit From line or an address close to the message body top.
        val emailSenderZone = if (headerCandidate == null) content.filter {
            it.box.top in (height * HEADER_END).toInt()..(height * EMAIL_SENDER_ZONE_END).toInt()
        } else emptyList()
        val emailSenderBlocks = mutableSetOf<OcrBlock>()
        var emailSenderHint: String? = null
        val fromBlock = emailSenderZone.firstOrNull { fromPattern.matches(it.text.trim()) }
        if (fromBlock != null) {
            val fromValue = fromPattern.matchEntire(fromBlock.text.trim())?.groupValues?.get(1)?.trim().orEmpty()
            val fromEmail = emailPattern.find(fromValue)?.value
            if (fromEmail != null || fromValue.isNotBlank()) {
                emailSenderHint = (fromEmail ?: fromValue.take(MAX_SENDER_HINT_LENGTH))
                emailSenderBlocks += fromBlock
            } else {
                val nextEmailBlock = emailSenderZone.firstOrNull {
                    it.box.top >= fromBlock.box.bottom && it.box.top - fromBlock.box.bottom <= FROM_LINE_GAP && emailPattern.containsMatchIn(it.text)
                }
                if (nextEmailBlock != null) {
                    emailSenderHint = emailPattern.find(nextEmailBlock.text)?.value
                    emailSenderBlocks += fromBlock
                    emailSenderBlocks += nextEmailBlock
                }
            }
        }
        if (emailSenderHint == null) {
            val emailBlock = emailSenderZone.firstOrNull { emailPattern.containsMatchIn(it.text) }
            if (emailBlock != null) {
                emailSenderHint = emailPattern.find(emailBlock.text)?.value
                emailSenderBlocks += emailBlock
                if (fromBlock != null) emailSenderBlocks += fromBlock
            }
        }
        val timeBlock = content.lastOrNull {
            isTime(it.text) && it.box.top >= height * TIME_ZONE_START && it.box.right >= width * TIME_RIGHT_EDGE
        }
        val dateBlock = timeBlock?.let { time ->
            content.lastOrNull { it.box.top < time.box.top && isDate(it.text) }
        }
        val body = content.filterNot { block ->
            block === headerCandidate || block in emailSenderBlocks || block === timeBlock || block === dateBlock ||
                isDate(block.text) || isAppChrome(block.text)
        }.joinToString("\n") { it.text.trim() }.trim()
        val hint = if (timeBlock != null || dateBlock != null) {
            ReceivedAtHint(timeBlock?.text?.trim(), dateBlock?.text?.trim(), null)
        } else null
        return SplitScreenText(headerCandidate?.text?.trim() ?: emailSenderHint, body, hint)
    }

    private fun isHeaderCandidate(text: String): Boolean {
        val value = text.trim()
        // A lone short label is a defensible chat/SMS sender hint. Multi-word text
        // at the top could be an email subject or message, so leave it in the body.
        return !isAppChrome(value) && value.length in 1..40 && !value.contains(Regex("\\s")) &&
            !value.contains(Regex("[.!?]\\s*$")) &&
            !isTime(value) && !isDate(value) && value.count { it.isLetterOrDigit() } >= 2
    }

    private fun isTime(text: String) = timePattern.matches(text.trim())
    private fun isDate(text: String) = datePattern.matches(text.trim())
    private fun isAppChrome(text: String) = text.trim().lowercase() in appChromeLabels

    private const val HEADER_END = 0.10
    private const val EMAIL_SENDER_ZONE_END = 0.40
    private const val MAX_SENDER_HINT_LENGTH = 80
    private const val FROM_LINE_GAP = 80
    private const val TIME_ZONE_START = 0.18
    private const val TIME_RIGHT_EDGE = 0.55
}
