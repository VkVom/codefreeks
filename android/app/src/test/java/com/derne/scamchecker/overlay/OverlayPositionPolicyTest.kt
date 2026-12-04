package com.derne.scamchecker.overlay

import org.junit.Assert.assertEquals
import org.junit.Test

class OverlayPositionPolicyTest {
    @Test
    fun snapsToNearestHorizontalEdgeAndClampsVerticalPosition() {
        val left = OverlayPositionPolicy.anchorFor(x = 20, y = 2000, screenWidth = 1080, screenHeight = 1920, buttonSize = 64)
        val right = OverlayPositionPolicy.anchorFor(x = 900, y = 2000, screenWidth = 1080, screenHeight = 1920, buttonSize = 64)

        assertEquals(OverlayPositionPolicy.Edge.LEFT, left.edge)
        assertEquals(1f, left.verticalFraction)
        assertEquals(OverlayPositionPolicy.Edge.RIGHT, right.edge)
        assertEquals(1f, right.verticalFraction)
    }

    @Test
    fun restoresAnchorAtSameRelativeHeightAfterRotation() {
        val anchor = OverlayPositionPolicy.anchorFor(x = 980, y = 500, screenWidth = 1080, screenHeight = 1920, buttonSize = 64)

        val restored = OverlayPositionPolicy.positionFor(anchor, screenWidth = 1920, screenHeight = 1080, buttonSize = 64)

        assertEquals(OverlayPositionPolicy.Position(1856, 273), restored)
    }

    @Test
    fun clampsRestoredAnchorWhenAvailableHeightIsZero() {
        val anchor = OverlayPositionPolicy.Anchor(OverlayPositionPolicy.Edge.LEFT, 1f)

        assertEquals(OverlayPositionPolicy.Position(0, 0), OverlayPositionPolicy.positionFor(anchor, 64, 64, 64))
    }
}
