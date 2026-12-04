package com.derne.scamchecker.capture

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** A synthetic FLAG_SECURE page for validating the protected-frame path in debug builds. */
class SecureTestActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(28), dp(28), dp(28))
            setBackgroundColor(Color.WHITE)
        }
        content.addView(TextView(this).apply {
            text = "Protected screen test"
            textSize = 26f
            typeface = android.graphics.Typeface.SERIF
            setTextColor(0xFF2F3437.toInt())
        })
        content.addView(TextView(this).apply {
            text = "This synthetic page uses FLAG_SECURE. Start the floating button, tap Scan, and approve the screen capture prompt to check the protected-frame message."
            textSize = 16f
            setTextColor(0xFF6C7174.toInt())
            setPadding(0, dp(12), 0, dp(12))
        })
        content.addView(Button(this).apply {
            text = "Back to setup"
            isAllCaps = false
            setOnClickListener { finish() }
        })
        setContentView(content)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
