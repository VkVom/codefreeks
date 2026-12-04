package com.derne.scamchecker.ocr

import android.graphics.Bitmap
import com.derne.scamchecker.model.Box
import com.derne.scamchecker.model.OcrBlock
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.TextRecognizer
import java.util.concurrent.Executors

/** Bundled offline recognizer for Latin and Devanagari message text. */
class MlKitOcrEngine : OcrEngine {
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "scam-checker-ocr").apply { isDaemon = true }
    }
    private val recognizer: TextRecognizer = TextRecognition.getClient(
        DevanagariTextRecognizerOptions.Builder().build()
    )
    private var activeTasks = 0
    private var closeRequested = false
    private var disposed = false

    override fun recognize(bitmap: Bitmap, onComplete: (Result<OcrResult>) -> Unit) {
        synchronized(this) {
            if (closeRequested || disposed) {
                onComplete(Result.failure(IllegalStateException("OCR engine is closed")))
                return
            }
            activeTasks++
        }
        try {
            executor.execute {
                try {
                    val task = recognizer.process(InputImage.fromBitmap(bitmap, 0))
                    task.addOnCompleteListener(executor) { completed ->
                        try {
                            if (!completed.isSuccessful) {
                                onComplete(Result.failure(IllegalStateException("OCR did not complete")))
                            } else {
                                onComplete(runCatching { mapResult(completed.result) })
                            }
                        } finally {
                            finishTask()
                        }
                    }
                } catch (_: RuntimeException) {
                    try {
                        onComplete(Result.failure(IllegalStateException("OCR could not start")))
                    } finally {
                        finishTask()
                    }
                }
            }
        } catch (_: RuntimeException) {
            try {
                onComplete(Result.failure(IllegalStateException("OCR could not start")))
            } finally {
                finishTask()
            }
        }
    }

    private fun mapResult(text: com.google.mlkit.vision.text.Text): OcrResult {
        val blocks = text.textBlocks.flatMap { block ->
            block.lines.mapNotNull { line ->
                val bounds = line.boundingBox ?: return@mapNotNull null
                val confidence = line.confidence.takeIf { it > 0f && it <= 1f }
                OcrBlock(
                    text = line.text,
                    box = Box(bounds.left, bounds.top, bounds.right, bounds.bottom),
                    confidence = confidence
                )
            }
        }
        val script = ScriptDetector.detect(blocks.joinToString("\n") { it.text })
        val confidenceValues = blocks.mapNotNull { it.confidence }
        val averageConfidence = confidenceValues.takeIf { it.isNotEmpty() }?.average()?.toFloat()
        return OcrResult(
            blocks = blocks,
            language = script.language,
            averageConfidence = averageConfidence,
            containsKannada = script.containsKannada
        )
    }

    @Synchronized
    override fun close() {
        closeRequested = true
        if (activeTasks == 0) dispose()
    }

    @Synchronized
    private fun finishTask() {
        activeTasks = (activeTasks - 1).coerceAtLeast(0)
        if (closeRequested && activeTasks == 0) dispose()
    }

    private fun dispose() {
        if (disposed) return
        disposed = true
        recognizer.close()
        executor.shutdown()
    }
}
