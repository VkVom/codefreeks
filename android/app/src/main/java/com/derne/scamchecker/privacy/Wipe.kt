package com.derne.scamchecker.privacy

import android.graphics.Bitmap

object Wipe {
    fun recycle(bitmap: Bitmap) { if (!bitmap.isRecycled) bitmap.recycle() }
    fun clear(chars: CharArray) { chars.fill('\u0000') }
    // JVM String storage is immutable and cannot be reliably zeroed; this only shortens references.
}
