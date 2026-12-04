package com.derne.scamchecker.ui

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.derne.scamchecker.permissions.GrantState
import com.derne.scamchecker.permissions.PermissionManager
import com.derne.scamchecker.permissions.PermissionSnapshot
import com.derne.scamchecker.overlay.OverlayService
import com.derne.scamchecker.BuildConfig
import com.derne.scamchecker.capture.SecureTestActivity
import com.derne.scamchecker.capture.CaptureSampleActivity

class MainActivity : Activity() {
    private lateinit var scrollContainer: ScrollView
    private lateinit var permissionManager: PermissionManager
    private lateinit var overlayStatus: TextView
    private lateinit var overlayAction: Button
    private lateinit var notificationStatus: TextView
    private lateinit var notificationAction: Button
    private lateinit var setupStatus: TextView
    private lateinit var startOverlayAction: Button
    private var hasRequestedNotifications = false
    private var restoredScrollY = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = CANVAS
        window.navigationBarColor = CANVAS
        window.decorView.systemUiVisibility = 0
        permissionManager = PermissionManager(this)
        hasRequestedNotifications = savedInstanceState?.getBoolean(KEY_HAS_REQUESTED_NOTIFICATIONS) ?: false
        restoredScrollY = savedInstanceState?.getInt(KEY_SCROLL_Y) ?: 0
        setContentView(createContent())
        renderPermissionState(permissionManager.currentSnapshot())
    }

    override fun onResume() {
        super.onResume()
        if (::permissionManager.isInitialized && ::overlayStatus.isInitialized) {
            renderPermissionState(permissionManager.currentSnapshot())
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(KEY_HAS_REQUESTED_NOTIFICATIONS, hasRequestedNotifications)
        if (::scrollContainer.isInitialized) outState.putInt(KEY_SCROLL_Y, scrollContainer.scrollY)
        super.onSaveInstanceState(outState)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_NOTIFICATIONS) {
            renderPermissionState(permissionManager.currentSnapshot())
        }
    }

    private fun createContent(): View {
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(CANVAS)
            clipToPadding = false
            isFocusableInTouchMode = true
            descendantFocusability = ViewGroup.FOCUS_BEFORE_DESCENDANTS
            isSaveEnabled = false
        }
        scrollContainer = scroll
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(22), dp(22), dp(30))
        }
        scroll.addView(
            content,
            ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )

        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
        }
        brand.addView(ImageView(this).apply {
            setImageResource(com.derne.scamchecker.R.drawable.scamly_logo)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(0xFF080808.toInt())
            contentDescription = "Scamly logo"
        }, LinearLayout.LayoutParams(dp(46), dp(46)))
        val brandText = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
        }
        brandText.addView(textView("Scamly", 21f, INK, bold = true))
        brandText.addView(textView("PRIVATE MESSAGE CHECK", 10f, MUTED, bold = true).apply { letterSpacing = 0.12f })
        brand.addView(brandText)
        content.addView(brand, margin(bottom = 30))

        content.addView(textView("Check a message\nbefore you act", 34f, INK, Typeface.SERIF), margin(bottom = 10))
        content.addView(
            textView(
                "Scan a message on screen. Review a redacted result, with capture and OCR kept on this phone.",
                16f,
                MUTED
            ),
            margin(bottom = 24)
        )

        addInformationSection(
            content,
            title = "Your screen stays yours",
            body = "Frames stay in memory on this phone. Scamly does not save or send screenshots or raw OCR text."
        )
        addInformationSection(
            content,
            title = "When capture is active",
            body = "Choose Entire screen in Android's prompt to switch between apps. Android shows a capture indicator while scanning is active. Tap Stop in the notification or system indicator to end it. Locking the phone or a secure screen can stop or block capture."
        )

        content.addView(textView("Get set up", 25f, INK, Typeface.SERIF), margin(top = 12, bottom = 6))
        content.addView(
            textView("Allow these once so Scamly can place the scan control over your messaging apps.", 15f, MUTED),
            margin(bottom = 14)
        )

        addPermissionSection(
            content,
            title = "Display over other apps",
            body = "Shows the floating Scan control above the app you're viewing.",
            status = { overlayStatus = it },
            action = { overlayAction = it },
            buttonLabel = "Open overlay settings",
            onClick = { permissionManager.openOverlaySettings() }
        )
        addPermissionSection(
            content,
            title = "Notifications",
            body = "Keeps the scan service visible while the floating control is active.",
            status = { notificationStatus = it },
            action = { notificationAction = it },
            buttonLabel = "Allow notifications",
            onClick = ::onNotificationAction
        )

        setupStatus = textView("", 15f, MUTED)
        content.addView(setupStatus, margin(top = 20))
        startOverlayAction = primaryButton("Start floating scan button", ::startFloatingButton)
        content.addView(startOverlayAction, margin(top = 12))
        startOverlayAction.isEnabled = false
        setActionEnabled(startOverlayAction, false)
        if (BuildConfig.DEBUG) {
            content.addView(
                secondaryButton("Open synthetic message sample", ::openCaptureSample),
                margin(top = 10)
            )
            content.addView(
                secondaryButton("Open protected-screen test", ::openSecureTestScreen),
                margin(top = 10)
            )
        }
        scroll.requestFocus()
        scroll.post { scroll.scrollTo(0, restoredScrollY.coerceAtLeast(0)) }
        return scroll
    }

    private fun addInformationSection(parent: LinearLayout, title: String, body: String) {
        val section = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(17), dp(18), dp(18))
            background = roundedSurface(SURFACE, BORDER, 18)
        }
        section.addView(textView(title, 17f, INK, bold = true), margin(bottom = 7))
        section.addView(textView(body, 14.5f, MUTED))
        parent.addView(section, margin(bottom = 10))
    }

    private fun addPermissionSection(
        parent: LinearLayout,
        title: String,
        body: String,
        status: (TextView) -> Unit,
        action: (Button) -> Unit,
        buttonLabel: String,
        onClick: () -> Unit
    ) {
        val section = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(17), dp(16), dp(17), dp(16))
            background = roundedSurface(SURFACE, BORDER, 16)
        }
        section.addView(textView(title, 16f, INK, bold = true), margin(bottom = 4))
        section.addView(textView(body, 14f, MUTED), margin(bottom = 8))
        val stateLabel = textView("", 13f, MUTED, bold = true)
        status(stateLabel)
        section.addView(stateLabel, margin(bottom = 8))
        val button = secondaryButton(buttonLabel, onClick)
        action(button)
        section.addView(button, matchWidth())
        parent.addView(section, margin(bottom = 12))
    }

    private fun renderPermissionState(state: PermissionSnapshot) {
        if (!::overlayStatus.isInitialized) return
        renderRow(state.overlay, overlayStatus, overlayAction, "Open overlay settings", "Overlay access allowed")

        when (state.notifications) {
            GrantState.GRANTED -> renderRow(state.notifications, notificationStatus, notificationAction, "", "Notifications allowed")
            GrantState.NOT_REQUIRED -> renderRow(
                state.notifications,
                notificationStatus,
                notificationAction,
                "",
                "Notifications not required"
            )
            GrantState.ACTION_REQUIRED -> {
                notificationStatus.text = "Permission needed"
                notificationStatus.setTextColor(AMBER_INK)
                setActionEnabled(notificationAction, true)
                notificationAction.text = if (hasRequestedNotifications) "Open notification settings" else "Allow notifications"
            }
        }

        startOverlayAction.isEnabled = state.allRequiredPermissionsGranted && !OverlayService.isRunning
        setActionEnabled(startOverlayAction, startOverlayAction.isEnabled)
        startOverlayAction.text = if (OverlayService.isRunning) "Floating button running (Stop in notification)" else "Start floating scan button"
        setupStatus.text = if (OverlayService.isRunning) {
            "Scan control is active. Use Stop in its notification to turn it off."
        } else if (state.allRequiredPermissionsGranted) {
            "You're ready to start scanning."
        } else {
            "Allow the permissions above to continue setup."
        }
    }

    private fun startFloatingButton() {
        if (!permissionManager.currentSnapshot().allRequiredPermissionsGranted) {
            renderPermissionState(permissionManager.currentSnapshot())
            return
        }
        val intent = Intent(this, OverlayService::class.java).setAction(OverlayService.ACTION_START)
        startForegroundService(intent)
        setupStatus.text = "Starting the scan control..."
        startOverlayAction.isEnabled = false
        setActionEnabled(startOverlayAction, false)
    }

    private fun openSecureTestScreen() {
        if (BuildConfig.DEBUG) startActivity(Intent(this, SecureTestActivity::class.java))
    }

    private fun openCaptureSample() {
        if (BuildConfig.DEBUG) startActivity(Intent(this, CaptureSampleActivity::class.java))
    }

    private fun renderRow(
        state: GrantState,
        status: TextView,
        action: Button,
        requiredLabel: String,
        grantedLabel: String
    ) {
        when (state) {
            GrantState.GRANTED -> {
                status.text = "Allowed"
                status.setTextColor(GREEN_INK)
                action.text = grantedLabel
                setActionEnabled(action, false)
            }
            GrantState.ACTION_REQUIRED -> {
                status.text = "Permission needed"
                status.setTextColor(AMBER_INK)
                action.text = requiredLabel
                setActionEnabled(action, true)
            }
            GrantState.NOT_REQUIRED -> {
                status.text = "Not required on this Android version"
                status.setTextColor(MUTED)
                action.text = grantedLabel
                setActionEnabled(action, false)
            }
        }
    }

    private fun setActionEnabled(action: Button, enabled: Boolean) {
        action.isEnabled = enabled
        val primary = ::startOverlayAction.isInitialized && action === startOverlayAction
        val fill = when {
            primary && enabled -> PRIMARY
            primary -> DISABLED_SURFACE
            enabled -> SURFACE
            else -> DISABLED_SURFACE
        }
        val text = when {
            primary && enabled -> CANVAS
            enabled -> INK
            else -> MUTED
        }
        action.backgroundTintList = null
        action.background = rippleBackground(fill, if (primary) 15 else 12, if (primary) null else BORDER)
        action.setTextColor(text)
    }

    private fun onNotificationAction() {
        val currentState = permissionManager.currentSnapshot().notifications
        if (currentState != GrantState.ACTION_REQUIRED) return
        if (hasRequestedNotifications) {
            permissionManager.openNotificationSettings()
        } else {
            hasRequestedNotifications = true
            permissionManager.requestNotifications(REQUEST_NOTIFICATIONS)
        }
    }

    private fun primaryButton(label: String, onClick: () -> Unit): Button = Button(this).apply {
        text = label
        textSize = 15f
        isAllCaps = false
        setTextColor(CANVAS)
        backgroundTintList = null
        background = rippleBackground(PRIMARY, 15, null)
        minHeight = dp(54)
        stateListAnimator = null
        setOnClickListener { onClick() }
    }

    private fun secondaryButton(label: String, onClick: () -> Unit): Button = Button(this).apply {
        text = label
        textSize = 14f
        isAllCaps = false
        setTextColor(INK)
        backgroundTintList = null
        background = rippleBackground(SURFACE, 12, BORDER)
        minHeight = dp(48)
        stateListAnimator = null
        setOnClickListener { onClick() }
    }

    private fun textView(
        value: String,
        sizeSp: Float,
        color: Int,
        typeface: Typeface? = Typeface.DEFAULT,
        bold: Boolean = false
    ): TextView = TextView(this).apply {
        text = value
        textSize = sizeSp
        setTextColor(color)
        this.typeface = if (bold && typeface != null) Typeface.create(typeface, Typeface.BOLD) else typeface
        setLineSpacing(dp(3).toFloat(), 1f)
        includeFontPadding = true
    }

    private fun roundedSurface(color: Int, stroke: Int, radiusDp: Int): GradientDrawable = GradientDrawable().apply {
        setColor(color)
        setStroke(dp(1), stroke)
        cornerRadius = dp(radiusDp).toFloat()
    }

    private fun rippleBackground(color: Int, radiusDp: Int, stroke: Int?): RippleDrawable {
        val content = GradientDrawable().apply {
            setColor(color)
            stroke?.let { setStroke(dp(1), it) }
            cornerRadius = dp(radiusDp).toFloat()
        }
        return RippleDrawable(ColorStateList.valueOf(0x33777777), content, null)
    }

    private fun margin(top: Int = 0, bottom: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(top)
            bottomMargin = dp(bottom)
        }

    private fun matchWidth(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val REQUEST_NOTIFICATIONS = 4102
        private const val KEY_HAS_REQUESTED_NOTIFICATIONS = "has_requested_notifications"
        private const val KEY_SCROLL_Y = "onboarding_scroll_y"
        private const val CANVAS = 0xFF111213.toInt()
        private const val SURFACE = 0xFF1B1D1F.toInt()
        private const val PRIMARY = 0xFFF7F6F4.toInt()
        private const val INK = 0xFFF7F6F4.toInt()
        private const val MUTED = 0xFFB4B5B6.toInt()
        private const val BORDER = 0xFF353739.toInt()
        private const val GREEN_INK = 0xFFE2E5E3.toInt()
        private const val AMBER_INK = 0xFFE8D8B5.toInt()
        private const val DISABLED_SURFACE = 0xFF303234.toInt()
    }
}
