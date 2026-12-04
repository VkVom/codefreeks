package com.derne.scamchecker.ocr

import android.graphics.Bitmap
import com.derne.scamchecker.model.OcrBlock
import java.io.Closeable

data class OcrResult(
    val blocks: List<OcrBlock>,
    val language: String,
    val averageConfidence: Float?,
    val containsKannada: Boolean
)

interface OcrEngine : Closeable {
    fun recognize(bitmap: Bitmap, onComplete: (Result<OcrResult>) -> Unit)
}
