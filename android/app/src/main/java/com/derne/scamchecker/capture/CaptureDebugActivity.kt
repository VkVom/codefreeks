package com.derne.scamchecker.capture

import android.app.Activity
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ReplacementSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.derne.scamchecker.BuildConfig
import java.util.Locale

/** Debug-only screen for inspecting the in-memory redacted scan result. */
class CaptureDebugActivity : Activity() {
    private var debugResult: OcrDebugResult? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = CANVAS
        window.navigationBarColor = CANVAS
        window.decorView.systemUiVisibility = 0

        val outcome = runCatching {
            CaptureOutcome.valueOf(intent.getStringExtra(CaptureService.EXTRA_OUTCOME) ?: CaptureOutcome.CAPTURE_ERROR.name)
        }.getOrDefault(CaptureOutcome.CAPTURE_ERROR)
        if (BuildConfig.DEBUG && outcome == CaptureOutcome.OCR_COMPLETE) debugResult = OcrDebugStore.take()
        setContentView(createContent(outcome))
    }

    private fun createContent(outcome: CaptureOutcome): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(24), dp(22), dp(18))
            setBackgroundColor(CANVAS)
        }
        root.addView(label("Scan result", 32f, INK, Typeface.SERIF), margin(bottom = 7))
        root.addView(
            label("Text is OCR'd and redacted on this phone. Frames are not saved or sent.", 15f, MUTED),
            margin(bottom = 18)
        )

        val content = when (outcome) {
            CaptureOutcome.OCR_COMPLETE -> ocrContent()
            CaptureOutcome.CAPTURE_BLOCKED -> "Couldn't scan this screen. Try another screen."
            CaptureOutcome.CAPTURE_TIMEOUT -> "The screen didn't produce a usable frame in time. Return to the message and try again."
            CaptureOutcome.CAPTURE_ERROR, CaptureOutcome.OCR_ERROR -> "The scan couldn't finish. Try again."
            CaptureOutcome.NO_TEXT_FOUND -> "No readable text was found. Try a message with larger, clearer text."
            CaptureOutcome.SESSION_READY -> "Screen capture is ready."
            CaptureOutcome.SESSION_ENDED -> "The screen capture session ended. Tap Scan to start a new one."
        }
        val body = TextView(this).apply {
            text = content
            textSize = 16f
            setTextColor(INK)
            setLineSpacing(dp(4).toFloat(), 1f)
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(SURFACE)
                setStroke(dp(1), BORDER)
                cornerRadius = dp(16).toFloat()
            }
            setTextIsSelectable(BuildConfig.DEBUG && outcome == CaptureOutcome.OCR_COMPLETE)
        }
        val bodyScroll = ScrollView(this).apply {
            isFillViewport = true
            addView(body, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        root.addView(bodyScroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(Button(this).apply {
            text = "Done"
            textSize = 16f
            isAllCaps = false
            setTextColor(CANVAS)
            backgroundTintList = android.content.res.ColorStateList.valueOf(BUTTON)
            minHeight = dp(54)
            setOnClickListener { finish() }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(14)
        })
        return root
    }

    private fun ocrContent(): CharSequence {
        val result = debugResult
        if (result == null) return "OCR completed. No debug text is available in this build."
        val confidence = result.confidence?.let { String.format(Locale.US, "%.2f", it) } ?: "not available"
        val metadata = SpannableStringBuilder().apply {
            append("Language: ").append(result.language)
            append("  |  Confidence: ").append(confidence)
            append("  |  Lines: ").append(result.blockCount.toString())
            append("\nCapture to OCR: ").append(result.captureToOcrMs.toString()).append(" ms")
            append("  |  OCR: ").append(result.ocrMs.toString()).append(" ms")
            if (result.containsKannada) append("\nKannada detected; Kannada OCR is not enabled in Phase 1.")
            append("\n\nRedacted message\n\n")
            append("Sender: ").append(result.message.senderHint ?: "not detected")
            result.message.receivedAtHint?.let { hint ->
                append("\nReceived time shown: ").append(hint.timeText ?: "not detected")
                hint.dateLabel?.let { append(" ").append(it) }
            }
            if (result.message.redactions.isNotEmpty()) {
                append("\n\nRedactions\n")
                result.message.redactions.forEachIndexed { index, redaction ->
                    val chip = "${redaction.type} × ${redaction.count}"
                    val start = length
                    append(chip)
                    setSpan(
                        RedactionChipSpan(dp(8), dp(4), CHIP_SURFACE, INK),
                        start,
                        length,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                    if (index < result.message.redactions.lastIndex) append("  ")
                }
            }
            append("\n\n")
        }
        return android.text.SpannableStringBuilder().apply {
            append(metadata)
            append(result.message.bodyText)
            val entities = buildList {
                result.message.extracted.urls.forEach { add("URL: $it") }
                result.message.extracted.phones.forEach { add("Phone: $it") }
                result.message.extracted.upiIds.forEach { add("UPI: $it") }
                result.message.extracted.emails.forEach { add("Email: $it") }
                result.message.extracted.mentionedTimes.forEach { add("Mentioned: $it") }
            }
            if (entities.isNotEmpty()) append("\n\nExtracted\n").append(entities.joinToString("\n"))
        }
    }

    private fun label(text: String, size: Float, color: Int, typeface: Typeface? = Typeface.DEFAULT): TextView =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            this.typeface = typeface
            setLineSpacing(dp(3).toFloat(), 1f)
            gravity = Gravity.START
        }

    private fun margin(bottom: Int = 0, top: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(bottom)
            topMargin = dp(top)
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private class RedactionChipSpan(
        private val horizontalPadding: Int,
        private val verticalPadding: Int,
        private val backgroundColor: Int,
        private val foregroundColor: Int
    ) : ReplacementSpan() {
        override fun getSize(paint: Paint, text: CharSequence, start: Int, end: Int, fontMetrics: Paint.FontMetricsInt?): Int {
            fontMetrics?.let {
                paint.getFontMetricsInt(it)
                it.top -= verticalPadding
                it.ascent -= verticalPadding
                it.descent += verticalPadding
                it.bottom += verticalPadding
            }
            return paint.measureText(text, start, end).toInt() + horizontalPadding * 2
        }

        override fun draw(
            canvas: Canvas,
            text: CharSequence,
            start: Int,
            end: Int,
            x: Float,
            top: Int,
            y: Int,
            bottom: Int,
            paint: Paint
        ) {
            val oldColor = paint.color
            val oldStyle = paint.style
            val metrics = paint.fontMetrics
            val label = text.subSequence(start, end).toString()
            val right = x + paint.measureText(label) + horizontalPadding * 2
            val chipRect = RectF(x, y + metrics.ascent - verticalPadding, right, y + metrics.descent + verticalPadding)
            paint.color = backgroundColor
            paint.style = Paint.Style.FILL
            canvas.drawRoundRect(chipRect, verticalPadding.toFloat(), verticalPadding.toFloat(), paint)
            paint.color = foregroundColor
            canvas.drawText(label, x + horizontalPadding, y.toFloat(), paint)
            paint.color = oldColor
            paint.style = oldStyle
        }
    }

    override fun onDestroy() {
        debugResult = null
        super.onDestroy()
    }

    companion object {
        private const val CANVAS = 0xFF111213.toInt()
        private const val SURFACE = 0xFF1B1D1F.toInt()
        private const val BORDER = 0xFF353739.toInt()
        private const val BUTTON = 0xFFF7F6F4.toInt()
        private const val INK = 0xFFF7F6F4.toInt()
        private const val MUTED = 0xFFB4B5B6.toInt()
        private const val CHIP_SURFACE = 0xFF383A3C.toInt()
    }
}
