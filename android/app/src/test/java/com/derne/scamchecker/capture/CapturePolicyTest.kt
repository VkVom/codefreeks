package com.derne.scamchecker.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CapturePolicyTest {
    @Test
    fun identifiesNearlyUniformDarkProtectedFrames() {
        val pixels = IntArray(256) { 0xFF101010.toInt() }
        pixels[20] = 0xFF121111.toInt()

        assertTrue(BlankFramePolicy.isProtectedDarkFrame(pixels))
    }

    @Test
    fun keepsDetailedDarkScreensAndBrightUniformScreens() {
        val detailed = IntArray(256) { index -> if (index % 2 == 0) 0xFF101010.toInt() else 0xFF444444.toInt() }
        val bright = IntArray(256) { 0xFFEFEFEF.toInt() }

        assertFalse(BlankFramePolicy.isProtectedDarkFrame(detailed))
        assertFalse(BlankFramePolicy.isProtectedDarkFrame(bright))
        assertFalse(BlankFramePolicy.isProtectedDarkFrame(intArrayOf(0xFF000000.toInt())))
    }

    @Test
    fun cropsAllSystemInsetsWithoutProducingInvalidDimensions() {
        assertEquals(
            CaptureCropPolicy.CropRect(left = 12, top = 80, width = 960, height = 1820),
            CaptureCropPolicy.cropRect(width = 1000, height = 2000, left = 12, top = 80, right = 28, bottom = 100)
        )
        assertEquals(
            CaptureCropPolicy.CropRect(9, 9, 1, 1),
            CaptureCropPolicy.cropRect(width = 10, height = 10, left = 40, top = 9, right = 4, bottom = 9)
        )
    }

    @Test
    fun freshFrameMustBeNewerThanRequestAndWaitForSettleDelay() {
        assertFalse(FreshFramePolicy.shouldProcess(frameSequence = 8, requestSequence = 8, settleDelayComplete = true))
        assertFalse(FreshFramePolicy.shouldProcess(frameSequence = 9, requestSequence = 8, settleDelayComplete = false))
        assertTrue(FreshFramePolicy.shouldProcess(frameSequence = 9, requestSequence = 8, settleDelayComplete = true))
    }
}
