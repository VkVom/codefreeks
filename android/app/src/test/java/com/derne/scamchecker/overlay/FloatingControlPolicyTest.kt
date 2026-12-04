package com.derne.scamchecker.overlay

import org.junit.Assert.assertEquals
import org.junit.Test

class FloatingControlPolicyTest {
    @Test
    fun collapsedAndExpandedTouchTargetsHaveTheSpecifiedSize() {
        assertEquals(56, FloatingControlPolicy.COLLAPSED_TOUCH_SIZE_DP)
        assertEquals(48, FloatingControlPolicy.COLLAPSED_ICON_SIZE_DP)
        assertEquals(64, FloatingControlPolicy.EXPANDED_SCAN_SIZE_DP)
        assertEquals(48, FloatingControlPolicy.CLOSE_SIZE_DP)
        assertEquals(120, FloatingControlPolicy.expandedWidthDp())
    }

    @Test
    fun expandedControlsCollapseAfterFourSeconds() {
        assertEquals(4_000L, FloatingControlPolicy.AUTO_COLLAPSE_DELAY_MS)
    }
}
