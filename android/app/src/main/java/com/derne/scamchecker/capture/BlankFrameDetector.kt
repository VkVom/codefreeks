package com.derne.scamchecker.capture

import android.graphics.Bitmap

/** Samples a coarse grid so full-screen protected/black frames can be recognized cheaply. */
class BlankFrameDetector {
    fun isProtected(bitmap: Bitmap): Boolean {
        if (bitmap.width < GRID_SIZE || bitmap.height < GRID_SIZE) return false
        val samples = IntArray(GRID_SIZE * GRID_SIZE)
        var index = 0
        for (row in 0 until GRID_SIZE) {
            val y = (row * (bitmap.height - 1)) / (GRID_SIZE - 1)
            for (column in 0 until GRID_SIZE) {
                val x = (column * (bitmap.width - 1)) / (GRID_SIZE - 1)
                samples[index++] = bitmap.getPixel(x, y)
            }
        }
        return BlankFramePolicy.isProtectedDarkFrame(samples)
    }

    private companion object {
        const val GRID_SIZE = 16
    }
}
