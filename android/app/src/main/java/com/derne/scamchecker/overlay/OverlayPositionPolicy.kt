package com.derne.scamchecker.overlay

object FloatingControlPolicy {
    const val COLLAPSED_TOUCH_SIZE_DP = 56
    const val COLLAPSED_ICON_SIZE_DP = 48
    const val EXPANDED_SCAN_SIZE_DP = 64
    const val CLOSE_SIZE_DP = 48
    const val CONTROL_GAP_DP = 8
    const val AUTO_COLLAPSE_DELAY_MS = 4_000L

    fun expandedWidthDp(): Int = EXPANDED_SCAN_SIZE_DP + CONTROL_GAP_DP + CLOSE_SIZE_DP
}

/** Pure positioning rules for keeping the floating button anchored through drags and rotation. */
object OverlayPositionPolicy {
    enum class Edge { LEFT, RIGHT }

    data class Anchor(val edge: Edge, val verticalFraction: Float)

    data class Position(val x: Int, val y: Int)

    fun anchorFor(x: Int, y: Int, screenWidth: Int, screenHeight: Int, buttonSize: Int): Anchor {
        return anchorFor(x, y, screenWidth, screenHeight, buttonSize, buttonSize)
    }

    fun anchorFor(x: Int, y: Int, screenWidth: Int, screenHeight: Int, buttonWidth: Int, buttonHeight: Int): Anchor {
        val maxX = (screenWidth - buttonWidth).coerceAtLeast(0)
        val maxY = (screenHeight - buttonHeight).coerceAtLeast(0)
        val edge = if (x + buttonWidth / 2 < screenWidth / 2) Edge.LEFT else Edge.RIGHT
        val fraction = if (maxY == 0) 0f else y.coerceIn(0, maxY).toFloat() / maxY
        return Anchor(edge, fraction)
    }

    fun positionFor(anchor: Anchor, screenWidth: Int, screenHeight: Int, buttonSize: Int): Position {
        return positionFor(anchor, screenWidth, screenHeight, buttonSize, buttonSize)
    }

    fun positionFor(anchor: Anchor, screenWidth: Int, screenHeight: Int, buttonWidth: Int, buttonHeight: Int): Position {
        val maxX = (screenWidth - buttonWidth).coerceAtLeast(0)
        val maxY = (screenHeight - buttonHeight).coerceAtLeast(0)
        val x = if (anchor.edge == Edge.LEFT) 0 else maxX
        val y = (anchor.verticalFraction.coerceIn(0f, 1f) * maxY).toInt()
        return Position(x, y.coerceIn(0, maxY))
    }
}
