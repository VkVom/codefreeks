package com.derne.scamchecker.capture

/** Pure pixel checks so protected-frame behavior can be tested on the JVM. */
object BlankFramePolicy {
    // Secure-window captures are blacked out. Ordinary dark-mode apps use
    // charcoal/colored backgrounds, so do not classify those as protected.
    private const val DARK_CHANNEL_MAX = 8
    private const val CHANNEL_TOLERANCE = 5
    private const val REQUIRED_MATCH_FRACTION = 1.0
    private const val MIN_SAMPLE_COUNT = 16

    fun isProtectedDarkFrame(samples: IntArray): Boolean {
        if (samples.size < MIN_SAMPLE_COUNT) return false
        val anchor = samples.first()
        if (!isDark(anchor)) return false
        val matching = samples.count { isDark(it) && closeTo(it, anchor) }
        return matching.toDouble() / samples.size >= REQUIRED_MATCH_FRACTION
    }

    private fun isDark(color: Int): Boolean =
        red(color) <= DARK_CHANNEL_MAX && green(color) <= DARK_CHANNEL_MAX && blue(color) <= DARK_CHANNEL_MAX

    private fun closeTo(first: Int, second: Int): Boolean =
        kotlin.math.abs(red(first) - red(second)) <= CHANNEL_TOLERANCE &&
            kotlin.math.abs(green(first) - green(second)) <= CHANNEL_TOLERANCE &&
            kotlin.math.abs(blue(first) - blue(second)) <= CHANNEL_TOLERANCE

    private fun red(color: Int) = (color shr 16) and 0xFF
    private fun green(color: Int) = (color shr 8) and 0xFF
    private fun blue(color: Int) = color and 0xFF
}

object CaptureCropPolicy {
    data class CropRect(val left: Int, val top: Int, val width: Int, val height: Int)

    fun cropRect(width: Int, height: Int, left: Int, top: Int, right: Int, bottom: Int): CropRect {
        val safeWidth = width.coerceAtLeast(1)
        val safeHeight = height.coerceAtLeast(1)
        val cropLeft = left.coerceIn(0, safeWidth - 1)
        val cropTop = top.coerceIn(0, safeHeight - 1)
        val cropRight = (safeWidth - right.coerceAtLeast(0)).coerceIn(cropLeft + 1, safeWidth)
        val cropBottom = (safeHeight - bottom.coerceAtLeast(0)).coerceIn(cropTop + 1, safeHeight)
        return CropRect(cropLeft, cropTop, cropRight - cropLeft, cropBottom - cropTop)
    }
}

/** Only consume a frame produced after the user requested a scan and after the settle delay. */
object FreshFramePolicy {
    fun shouldProcess(frameSequence: Long, requestSequence: Long, settleDelayComplete: Boolean): Boolean =
        settleDelayComplete && frameSequence > requestSequence
}


