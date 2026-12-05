package com.derne.scamchecker.capture

import android.app.Activity
import android.graphics.Canvas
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
import com.derne.scamchecker.pipeline.ScanApiClient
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
        if (BuildConfig.DEBUG) {
            val captured = OcrDebugStore.take()
            if (outcome == CaptureOutcome.OCR_COMPLETE) debugResult = captured
        }
        setContentView(createContent(outcome))
    }

    private fun createContent(outcome: CaptureOutcome): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(24), dp(22), dp(18))
            setBackgroundColor(CANVAS)
        }
        root.addView(label("Message check", 32f, INK, Typeface.SERIF), margin(bottom = 7))
        root.addView(
            label("Your screenshot stays on your phone. Private details are hidden before Scamly checks the message.", 15f, MUTED),
            margin(bottom = 18)
        )

        if (outcome == CaptureOutcome.SERVER_ANALYSIS_COMPLETE) {
            root.addView(
                serverAnalysisView(),
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            )
            root.addView(doneButton(), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(14)
            })
            return root
        }

        val content = when (outcome) {
            CaptureOutcome.SERVER_ANALYSIS_COMPLETE -> ""
            CaptureOutcome.SERVER_ANALYSIS_ERROR -> "Scamly couldn't finish checking this message.\n\n${intent.getStringExtra(CaptureService.EXTRA_SERVER_ERROR) ?: "Check your server details and try again."}"
            CaptureOutcome.PRIVACY_BLOCKED -> "Scamly couldn't safely prepare this message, so nothing was sent. Try scanning only the message bubble."
            CaptureOutcome.OCR_COMPLETE -> ocrContent()
            CaptureOutcome.CAPTURE_BLOCKED -> when (intent.getStringExtra(CaptureService.EXTRA_FAILURE_REASON)) {
                "UNIFORM_NEAR_BLACK_FRAME" -> "The captured frame was uniformly near-black, so Scamly treated it as protected content."
                "PROTECTION_WARNING_TEXT" -> "This app does not allow its screen to be captured. Try another screen."
                else -> "Couldn't scan this screen. Try another screen."
            }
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
        root.addView(doneButton(), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(14)
        })
        return root
    }

    private fun doneButton() = Button(this).apply {
        text = "Done"
        textSize = 16f
        isAllCaps = false
        setTextColor(CANVAS)
        backgroundTintList = android.content.res.ColorStateList.valueOf(BUTTON)
        minHeight = dp(54)
        setOnClickListener { finish() }
    }

    private fun serverAnalysisView(): View {
        val raw = intent.getStringExtra(CaptureService.EXTRA_SERVER_RESPONSE)
            ?: return messageCard("The server returned an empty result. Scan again.")
        val result = runCatching {
            org.json.JSONObject(raw).getJSONObject("result")
        }.getOrNull() ?: return messageCard("The server result could not be displayed. Scan again.")

        val band = result.optString("band", "unknown").lowercase(Locale.ROOT)
        val (riskTitle, guidance, riskColor) = when (band) {
            "high" -> Triple("High risk", "Do not open links or share codes. Contact the organization using its official app or number.", 0xFFFF7777.toInt())
            "moderate" -> Triple("Moderate risk", "Pause before acting. Check with the organization using an official app or number.", 0xFFFFCA70.toInt())
            "low" -> Triple("Low risk", "No strong warning signs found. Still be careful with unexpected requests.", 0xFF86D7A0.toInt())
            else -> Triple("Risk is unclear", "Pause and check with the sender through a trusted channel.", INK)
        }

        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val summary = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = surfaceBackground()
            addView(label("Message check", 13f, MUTED), margin(bottom = 8))
            addView(label(riskTitle, 27f, riskColor, Typeface.DEFAULT_BOLD), margin(bottom = 10))
            addView(label(guidance, 16f, INK))
        }
        content.addView(summary, margin(bottom = 12))

        val scanId = runCatching {
            org.json.JSONObject(raw).optString("id")
        }.getOrDefault("")
        if (scanId.isNotBlank() && ScanApiClient.isConfigured(this)) {
            content.addView(aiExplanationCard(scanId), margin(bottom = 12))
        }

        val details = TextView(this).apply {
            text = serverAnalysisContent()
            textSize = 15f
            setTextColor(INK)
            setLineSpacing(dp(4).toFloat(), 1f)
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = surfaceBackground()
            visibility = View.GONE
        }
        val toggle = Button(this).apply {
            text = "View more"
            isAllCaps = false
            setTextColor(INK)
            backgroundTintList = android.content.res.ColorStateList.valueOf(CHIP_SURFACE)
            minHeight = dp(48)
            setOnClickListener {
                val showDetails = details.visibility != View.VISIBLE
                details.visibility = if (showDetails) View.VISIBLE else View.GONE
                text = if (showDetails) "View less" else "View more"
            }
        }
        content.addView(toggle, margin(bottom = 10))
        content.addView(details)

        return ScrollView(this).apply {
            isFillViewport = true
            addView(content, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
    }

    private fun aiExplanationCard(scanId: String): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(17), dp(18), dp(17))
            background = surfaceBackground()
        }
        card.addView(label("Want a simpler explanation?", 17f, INK, Typeface.DEFAULT_BOLD), margin(bottom = 5))
        card.addView(
            label("Optional AI advice sends the redacted message and warning signals to Groq. Groq's data policy applies; Scamly's risk result stays rule-based.", 13f, MUTED),
            margin(bottom = 12),
        )

        val responseText = TextView(this).apply {
            textSize = 15f
            setTextColor(INK)
            setLineSpacing(dp(4).toFloat(), 1f)
            visibility = View.GONE
        }
        val explainButton = Button(this).apply {
            text = "Explain this message"
            textSize = 15f
            isAllCaps = false
            setTextColor(CANVAS)
            backgroundTintList = android.content.res.ColorStateList.valueOf(BUTTON)
            minHeight = dp(50)
            setOnClickListener {
                isEnabled = false
                text = "Preparing explanation…"
                responseText.visibility = View.GONE
                ScanApiClient.requestExplanation(this@CaptureDebugActivity, scanId) { result ->
                    result.fold(
                        onSuccess = { explanation ->
                            responseText.text = buildString {
                                append("In short\n").append(explanation.summary)
                                if (explanation.actions.isNotEmpty()) {
                                    append("\n\nWhat you can do\n")
                                    explanation.actions.forEach { append("• ").append(it).append('\n') }
                                }
                            }.trimEnd()
                            responseText.setTextColor(INK)
                            isEnabled = true
                            text = "Refresh explanation"
                        },
                        onFailure = { error ->
                            responseText.text = error.message
                                ?: "AI explanation is unavailable. Your Scamly result still works."
                            responseText.setTextColor(MUTED)
                            isEnabled = true
                            text = "Try again"
                        },
                    )
                    responseText.visibility = View.VISIBLE
                }
            }
        }
        card.addView(explainButton, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        card.addView(responseText, margin(top = 12))
        card.addView(
            label("The AI reply is not saved with your scan and can be wrong.", 11f, MUTED),
            margin(top = 10),
        )
        return card
    }

    private fun messageCard(message: String) = TextView(this).apply {
        text = message
        textSize = 16f
        setTextColor(INK)
        setPadding(dp(16), dp(16), dp(16), dp(16))
        background = surfaceBackground()
    }

    private fun surfaceBackground() = android.graphics.drawable.GradientDrawable().apply {
        setColor(SURFACE)
        setStroke(dp(1), BORDER)
        cornerRadius = dp(16).toFloat()
    }

    private fun serverAnalysisContent(): CharSequence {
        val raw = intent.getStringExtra(CaptureService.EXTRA_SERVER_RESPONSE)
            ?: return "The server returned an empty result. Scan again."
        return runCatching {
            val response = org.json.JSONObject(raw)
            val result = response.getJSONObject("result")
            val message = response.getJSONObject("message")
            buildString {
                val explanation = result.optJSONObject("explanation")
                val rules = explanation?.optJSONArray("rules")
                if (rules != null && rules.length() > 0) {
                    append("Why Scamly flagged it\n")
                    for (index in 0 until rules.length()) {
                        val rule = rules.optJSONObject(index) ?: continue
                        append("- ").append(friendlyReason(rule.optString("family", "")))
                        append('\n')
                    }
                }

                val source = result.optJSONObject("source")
                val urls = source?.optJSONArray("urls")
                if (urls != null && urls.length() > 0) {
                    append("\nLinks in the message\n")
                    for (index in 0 until urls.length()) {
                        val item = urls.optJSONObject(index) ?: continue
                        append("- ").append(item.optString("host", "Website link"))
                        append('\n')
                    }
                }

                append("\nMessage checked\n\n").append(message.optString("bodyText", ""))
                append("\n\nScamly can make mistakes. Verify unexpected requests using the organization's official app or phone number.")
            }
        }.getOrElse { "The server result could not be displayed. Scan again." }
    }

    private fun friendlyReason(family: String): String = when (family) {
        "asksForSecrets" -> "It asks for a code, PIN or password."
        "remoteAccess" -> "It asks you to install an app, open an APK or share your screen."
        "threat" -> "It threatens to block or suspend something."
        "urgency" -> "It pressures you to act quickly."
        "prize" -> "It offers a prize, refund or reward."
        "kyc" -> "It asks you to update identity details."
        "paymentPressure" -> "It asks you to pay a fee or send money."
        "authority" -> "It claims to be from an official organization."
        "secrecy" -> "It asks you to keep this secret."
        "jobScam" -> "It offers a job or easy money."
        "unknownCta" -> "It asks you to contact an unfamiliar number."
        else -> "Something in the message needs a closer look."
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
