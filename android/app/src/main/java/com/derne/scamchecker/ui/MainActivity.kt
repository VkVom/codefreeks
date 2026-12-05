package com.derne.scamchecker.ui

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.derne.scamchecker.permissions.GrantState
import com.derne.scamchecker.permissions.PermissionManager
import com.derne.scamchecker.permissions.PermissionSnapshot
import com.derne.scamchecker.overlay.OverlayService
import com.derne.scamchecker.pipeline.ScanApiClient
import com.derne.scamchecker.pipeline.ScanServerSettings

class MainActivity : Activity() {
    private lateinit var scrollContainer: ScrollView
    private lateinit var permissionManager: PermissionManager
    private lateinit var overlayStatus: TextView
    private lateinit var overlayAction: Button
    private lateinit var notificationStatus: TextView
    private lateinit var notificationAction: Button
    private lateinit var setupStatus: TextView
    private lateinit var startOverlayAction: Button
    private lateinit var serverUrlInput: EditText
    private lateinit var mobileApiKeyInput: EditText
    private lateinit var serverStatus: TextView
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
        }, LinearLayout.LayoutParams(dp(42), dp(42)))
        brand.addView(textView("Scamly", 22f, INK, bold = true).apply { setPadding(dp(12), 0, 0, 0) })
        content.addView(brand, margin(bottom = 24))

        content.addView(textView("Check before\nyou act.", 34f, INK, Typeface.SERIF), margin(bottom = 8))
        content.addView(
            textView("Three quick steps to scan a message.", 15f, MUTED),
            margin(bottom = 24)
        )

        val serverCard = sectionCard(content, "01  Connect to the server", "Use the server address and mobile key from your setup.")
        serverUrlInput = textInput(
            "Server URL (for example, https://scamly.example.com)",
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI,
            ScanServerSettings.baseUrl(this)
        )
        serverCard.addView(serverUrlInput, margin(bottom = 9))
        mobileApiKeyInput = textInput(
            "Mobile API key",
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
            ScanServerSettings.apiKey(this)
        )
        serverCard.addView(mobileApiKeyInput, margin(bottom = 10))
        serverCard.addView(secondaryButton("Save server details", ::saveServerConnection), matchWidth())
        serverStatus = textView("", 13f, MUTED)
        serverCard.addView(serverStatus, margin(top = 8))

        val permissionsCard = sectionCard(content, "02  Allow permissions", "These let Scamly show the scan button and keep scanning visible.")
        addPermissionRow(permissionsCard, "Show the scan button over other apps", { overlayStatus = it }, { overlayAction = it }, "Allow in settings", { permissionManager.openOverlaySettings() })
        addPermissionRow(permissionsCard, "Keep scanning visible in notifications", { notificationStatus = it }, { notificationAction = it }, "Allow notifications", ::onNotificationAction)

        val startCard = sectionCard(content, "03  Start scanning", "The floating button appears over your messaging apps.")
        setupStatus = textView("", 14f, MUTED)
        startCard.addView(setupStatus, margin(bottom = 10))
        startOverlayAction = primaryButton("Activate scan button", ::startFloatingButton)
        startCard.addView(startOverlayAction, matchWidth())
        startOverlayAction.isEnabled = false
        setActionEnabled(startOverlayAction, false)
        scroll.requestFocus()
        scroll.post { scroll.scrollTo(0, restoredScrollY.coerceAtLeast(0)) }
        return scroll
    }

    private fun sectionCard(parent: LinearLayout, title: String, description: String): LinearLayout {
        val section = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(17), dp(16), dp(17), dp(17))
            background = roundedSurface(SURFACE, BORDER, 17)
        }
        section.addView(textView(title, 18f, INK, bold = true), margin(bottom = 5))
        section.addView(textView(description, 14f, MUTED), margin(bottom = 13))
        parent.addView(section, margin(bottom = 13))
        return section
    }

    private fun addPermissionRow(
        parent: LinearLayout,
        title: String,
        status: (TextView) -> Unit,
        action: (Button) -> Unit,
        buttonLabel: String,
        onClick: () -> Unit
    ) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = roundedSurface(CANVAS, BORDER, 12)
        }
        row.addView(textView(title, 15f, INK, bold = true), margin(bottom = 4))
        val stateLabel = textView("", 13f, MUTED, bold = true)
        status(stateLabel)
        row.addView(stateLabel, margin(bottom = 8))
        val button = secondaryButton(buttonLabel, onClick)
        action(button)
        row.addView(button, matchWidth())
        parent.addView(row, margin(bottom = 9))
    }

    private fun renderPermissionState(state: PermissionSnapshot) {
        if (!::overlayStatus.isInitialized) return
        renderRow(state.overlay, overlayStatus, overlayAction, "Allow in settings", "Ready")

        when (state.notifications) {
            GrantState.GRANTED -> renderRow(state.notifications, notificationStatus, notificationAction, "Allow notifications", "Ready")
            GrantState.NOT_REQUIRED -> renderRow(
                state.notifications,
                notificationStatus,
                notificationAction,
                "",
                "Not needed on this phone"
            )
            GrantState.ACTION_REQUIRED -> {
                notificationStatus.text = "Needed to keep scanning visible"
                notificationStatus.setTextColor(AMBER_INK)
                setActionEnabled(notificationAction, true)
                notificationAction.text = if (hasRequestedNotifications) "Open notification settings" else "Allow notifications"
            }
        }

        val serverConfigured = ScanApiClient.isConfigured(this)
        serverStatus.text = if (serverConfigured) "Server details saved." else "Add server details before scanning."
        serverStatus.setTextColor(if (serverConfigured) GREEN_INK else MUTED)
        startOverlayAction.isEnabled = state.allRequiredPermissionsGranted && serverConfigured && !OverlayService.isRunning
        setActionEnabled(startOverlayAction, startOverlayAction.isEnabled)
        startOverlayAction.text = if (OverlayService.isRunning) "Scan button is on" else "Activate scan button"
        setupStatus.text = if (OverlayService.isRunning) {
            "The scan button is active. Stop it from the notification when finished."
        } else if (!serverConfigured) {
            "Save your server details to continue."
        } else if (state.allRequiredPermissionsGranted) {
            "You're ready to scan."
        } else {
            "Allow the two permissions above to continue."
        }
    }

    private fun startFloatingButton() {
        if (!ScanApiClient.isConfigured(this)) {
            setupStatus.text = "Save your server details before starting Scamly."
            return
        }
        if (!permissionManager.currentSnapshot().allRequiredPermissionsGranted) {
            renderPermissionState(permissionManager.currentSnapshot())
            return
        }
        val intent = Intent(this, OverlayService::class.java).setAction(OverlayService.ACTION_START)
        startForegroundService(intent)
        setupStatus.text = "Starting the scan button…"
        startOverlayAction.isEnabled = false
        setActionEnabled(startOverlayAction, false)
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

    private fun saveServerConnection() {
        val url = serverUrlInput.text.toString().trim()
        val key = mobileApiKeyInput.text.toString().trim()
        if (url.isBlank() || key.isBlank() || !(url.startsWith("https://") || url.startsWith("http://"))) {
            serverStatus.text = "Enter a valid server address and mobile key."
            serverStatus.setTextColor(AMBER_INK)
            return
        }
        ScanServerSettings.save(this, url, key)
        renderPermissionState(permissionManager.currentSnapshot())
    }

    private fun textInput(hintText: String, inputTypeValue: Int, value: String): EditText = EditText(this).apply {
        hint = hintText
        setText(value)
        textSize = 14f
        inputType = inputTypeValue
        minHeight = dp(50)
        setPadding(dp(12), dp(8), dp(12), dp(8))
        setTextColor(INK)
        setHintTextColor(MUTED)
        background = rippleBackground(SURFACE, 10, BORDER)
        if (inputTypeValue and InputType.TYPE_TEXT_VARIATION_PASSWORD != 0) {
            transformationMethod = android.text.method.PasswordTransformationMethod.getInstance()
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
