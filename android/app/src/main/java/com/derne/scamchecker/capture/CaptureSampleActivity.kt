package com.derne.scamchecker.capture

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** Twenty synthetic OCR fixtures, shown one at a time for debug-device checks. */
class CaptureSampleActivity : Activity() {
    private var sampleIndex = 0
    private lateinit var counter: TextView
    private lateinit var languageLabel: TextView
    private lateinit var messageText: TextView
    private lateinit var previousButton: Button
    private lateinit var nextButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = CANVAS
        window.navigationBarColor = CANVAS
        window.decorView.systemUiVisibility = 0
        sampleIndex = savedInstanceState?.getInt(KEY_SAMPLE_INDEX)?.coerceIn(SAMPLES.indices) ?: 0

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(24), dp(22), dp(22))
            setBackgroundColor(CANVAS)
        }
        val message = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(17), dp(18), dp(19))
            background = GradientDrawable().apply {
                setColor(SURFACE)
                setStroke(dp(1), BORDER)
                cornerRadius = dp(16).toFloat()
            }
        }
        message.addView(text("VM-SYNTHETIC", 13f, MUTED, Typeface.DEFAULT_BOLD), margin(bottom = 8))
        messageText = text("", 20f, INK)
        messageText.setLineSpacing(dp(4).toFloat(), 1f)
        message.addView(messageText)
        root.addView(message, margin(bottom = 14))
        // Keep controls and fixture labels low on screen so the scan focuses on the message.
        root.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))
        root.addView(text("Synthetic only · Scan the message above, then return for the next.", 13f, MUTED), margin(bottom = 8))
        counter = text("", 14f, MUTED, Typeface.DEFAULT_BOLD)
        root.addView(counter, margin(bottom = 4))
        languageLabel = text("", 14f, MUTED, Typeface.DEFAULT_BOLD)
        root.addView(languageLabel, margin(bottom = 8))

        val navigation = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        previousButton = button("Previous") { showSample(sampleIndex - 1) }
        nextButton = button("Next") { showSample(sampleIndex + 1) }
        navigation.addView(previousButton, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = dp(8)
        })
        navigation.addView(nextButton, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(navigation, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        setContentView(root)
        showSample(sampleIndex)
    }

    private fun showSample(index: Int) {
        sampleIndex = index.coerceIn(SAMPLES.indices)
        val sample = SAMPLES[sampleIndex]
        counter.text = "Message ${sampleIndex + 1} of ${SAMPLES.size}"
        languageLabel.text = "${sample.languageLabel} · ${sample.category} sample"
        messageText.text = sample.text
        previousButton.isEnabled = sampleIndex > 0
        nextButton.isEnabled = sampleIndex < SAMPLES.lastIndex
        previousButton.alpha = if (previousButton.isEnabled) 1f else 0.45f
        nextButton.alpha = if (nextButton.isEnabled) 1f else 0.45f
    }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        textSize = 15f
        isAllCaps = false
        setTextColor(CANVAS)
        backgroundTintList = android.content.res.ColorStateList.valueOf(BUTTON)
        minHeight = dp(50)
        setOnClickListener { action() }
    }

    private fun text(value: String, size: Float, color: Int, typeface: Typeface? = Typeface.DEFAULT): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            this.typeface = typeface
            gravity = Gravity.START
            setLineSpacing(dp(3).toFloat(), 1f)
        }

    private fun margin(bottom: Int): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(bottom)
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt(KEY_SAMPLE_INDEX, sampleIndex)
        super.onSaveInstanceState(outState)
    }

    companion object {
        private const val KEY_SAMPLE_INDEX = "sample_index"
        private const val CANVAS = 0xFF111213.toInt()
        private const val SURFACE = 0xFF1B1D1F.toInt()
        private const val BORDER = 0xFF353739.toInt()
        private const val BUTTON = 0xFFF7F6F4.toInt()
        private const val INK = 0xFFF7F6F4.toInt()
        private const val MUTED = 0xFFB4B5B6.toInt()
        private val SAMPLES = SyntheticSampleSet.all
    }
}
