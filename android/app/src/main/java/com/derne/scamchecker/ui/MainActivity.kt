package com.derne.scamchecker.ui

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.Button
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
            setPadding(dp(24), dp(40), dp(24), dp(32))
        }
        scroll.addView(
            content,
            ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )

        content.addView(textView("Check a message before you act", 31f, INK, Typeface.SERIF), margin(bottom = 12))
        content.addView(
            textView(
                "Tap Scan and approve screen sharing once. Keep it active to scan several apps without asking again.",
                17f,
                INK
            ),
            margin(bottom = 28)
        )

        addInformationSection(
            content,
            title = "What stays on this phone",
            body = "Frames stay in memory on this phone. They are never logged, saved, or sent anywhere."
        )
        addInformationSection(
            content,
            title = "When capture is active",
            body = "Choose Entire screen in Android’s prompt to switch between apps. Android shows a capture indicator while the session is active. Tap Stop in the notification or system indicator to end it. Locking the phone or a secure screen can stop or block capture."
        )

        content.addView(textView("Set up permissions", 22f, INK, Typeface.SERIF), margin(top = 8, bottom = 8))
        content.addView(
            textView("Both permissions are checked again when you return from Settings.", 15f, MUTED),
            margin(bottom = 16)
        )

        addPermissionSection(
            content,
            title = "Display over other apps",
            body = "Lets the floating scan button appear above your messaging app.",
            status = { overlayStatus = it },
            action = { overlayAction = it },
            buttonLabel = "Open overlay settings",
            onClick = { permissionManager.openOverlaySettings() }
        )
        addPermissionSection(
            content,
            title = "Notifications",
            body = "Android 13 and newer require this for the scan button’s visible service notification.",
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
                primaryButton("Open synthetic message sample", ::openCaptureSample),
                margin(top = 10)
            )
            content.addView(
                primaryButton("Open protected-screen test", ::openSecureTestScreen),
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
            setPadding(dp(18), dp(16), dp(18), dp(18))
            background = roundedSurface()
        }
        section.addView(textView(title, 18f, INK, Typeface.SERIF), margin(bottom = 6))
        section.addView(textView(body, 15f, MUTED))
        parent.addView(section, margin(bottom = 12))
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
            setPadding(dp(18), dp(16), dp(18), dp(18))
            background = roundedSurface()
        }
        section.addView(textView(title, 18f, INK, Typeface.SERIF), margin(bottom = 4))
        section.addView(textView(body, 15f, MUTED), margin(bottom = 8))
        val stateLabel = textView("", 14f, MUTED, bold = true)
        status(stateLabel)
        section.addView(stateLabel, margin(bottom = 8))
        val button = primaryButton(buttonLabel, onClick)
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
            "The floating scan button is active. Use Stop in its notification to turn it off."
        } else if (state.allRequiredPermissionsGranted) {
            "Permissions are set. Start the floating scan button when you are ready."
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
        setupStatus.text = "Starting the floating scan button…"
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
        action.backgroundTintList = ColorStateList.valueOf(if (enabled) INK else DISABLED_SURFACE)
        action.setTextColor(if (enabled) Color.WHITE else MUTED)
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
        setTextColor(Color.WHITE)
        backgroundTintList = ColorStateList.valueOf(INK)
        minHeight = dp(50)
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

    private fun roundedSurface(): GradientDrawable = GradientDrawable().apply {
        setColor(SURFACE)
        setStroke(dp(1), BORDER)
        cornerRadius = dp(8).toFloat()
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
        private const val CANVAS = Color.WHITE
        private const val SURFACE = Color.WHITE
        private const val INK = 0xFF2F3437.toInt()
        private const val MUTED = 0xFF6C7174.toInt()
        private const val BORDER = 0xFFEAEAEA.toInt()
        private const val GREEN_INK = 0xFF346538.toInt()
        private const val AMBER_INK = 0xFF956400.toInt()
        private const val DISABLED_SURFACE = 0xFFF1F2F2.toInt()
    }
}
