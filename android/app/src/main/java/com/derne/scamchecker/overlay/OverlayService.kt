package com.derne.scamchecker.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ResultReceiver
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.derne.scamchecker.BuildConfig
import com.derne.scamchecker.R
import com.derne.scamchecker.capture.CaptureDebugActivity
import com.derne.scamchecker.capture.CaptureOutcome
import com.derne.scamchecker.capture.CaptureService
import com.derne.scamchecker.capture.ConsentActivity
import kotlin.math.abs
import kotlin.math.roundToInt

class OverlayService : Service() {
    private lateinit var windowManager: WindowManager
    private lateinit var button: OverlayRoot
    private lateinit var scanControl: View
    private var params: WindowManager.LayoutParams? = null
    private lateinit var displayManager: android.hardware.display.DisplayManager
    private val handler = Handler(Looper.getMainLooper())
    private var buttonAttached = false
    private var isExpanded = false
    private var waitingForScanAfterConsent = false
    private var sessionReady = false
    private var downRawX = 0f
    private var downRawY = 0f
    private var downX = 0
    private var downY = 0
    private var dragging = false
    private var snapAnimator: ValueAnimator? = null
    private val touchSlop by lazy { ViewConfiguration.get(this).scaledTouchSlop }
    private val collapseMenu = Runnable { setExpanded(false) }

    private val displayListener = object : android.hardware.display.DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            if (displayId == android.view.Display.DEFAULT_DISPLAY) restorePosition()
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        displayManager = getSystemService(DISPLAY_SERVICE) as android.hardware.display.DisplayManager
        createNotificationChannel()
        displayManager.registerDisplayListener(displayListener, handler)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopCaptureSession()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SESSION_READY -> {
                sessionReady = true
                if (!waitingForScanAfterConsent) showCollapsed()
            }
            ACTION_SESSION_ENDED -> {
                sessionReady = false
                waitingForScanAfterConsent = false
                if (buttonAttached) showCollapsed()
            }
            ACTION_CONSENT_CANCELLED -> {
                waitingForScanAfterConsent = false
                if (buttonAttached) showCollapsed() else startOverlay()
            }
            ACTION_SCAN_FINISHED, ACTION_RESTORE -> {
                waitingForScanAfterConsent = false
                if (buttonAttached) showCollapsed() else startOverlay()
            }
            ACTION_START, null -> startOverlay()
            else -> return START_NOT_STICKY
        }
        return START_STICKY
    }

    private fun startOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Allow display over other apps before starting the scan button.", Toast.LENGTH_LONG).show()
            stopSelf()
            return
        }
        startAsForegroundService()
        isRunning = true
        if (buttonAttached) return

        button = OverlayRoot(this) { if (isExpanded) setExpanded(false) }
        configureControls(expanded = false)
        val layoutParams = WindowManager.LayoutParams(
            dp(FloatingControlPolicy.COLLAPSED_TOUCH_SIZE_DP),
            dp(FloatingControlPolicy.COLLAPSED_TOUCH_SIZE_DP),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            val anchor = savedAnchor()
            val position = OverlayPositionPolicy.positionFor(
                anchor,
                screenWidth(),
                screenHeight(),
                width,
                height
            )
            x = position.x
            y = position.y
        }
        params = layoutParams

        try {
            windowManager.addView(button, layoutParams)
            buttonAttached = true
        } catch (_: SecurityException) {
            Toast.makeText(this, "Overlay access is needed to show the scan button.", Toast.LENGTH_LONG).show()
            stopSelf()
        } catch (_: WindowManager.BadTokenException) {
            stopSelf()
        }
    }

    private fun startAsForegroundService() {
        val stopIntent = Intent(this, OverlayService::class.java).setAction(ACTION_STOP)
        val stopPendingIntent = PendingIntent.getService(
            this,
            NOTIFICATION_ID,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_scan)
            .setContentTitle("Scamly is ready")
            .setContentText("Tap the small Scan icon to open the scan control.")
            .setCategory(Notification.CATEGORY_SERVICE)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPendingIntent).build())
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun configureControls(expanded: Boolean) {
        button.removeAllViews()
        isExpanded = expanded
        if (!expanded) {
            val touchTarget = FrameLayout(this).apply {
                contentDescription = "Open scan controls"
                isClickable = true
                setOnTouchListener(::handleScanTouch)
                setOnClickListener { onScanControlTapped() }
                val visual = FrameLayout(this@OverlayService).apply {
                    background = circle(COLLAPSED_COLOR)
                    elevation = dp(3).toFloat()
                    addView(ScanGlyphView(this@OverlayService), FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
                }
                addView(visual, FrameLayout.LayoutParams(dp(FloatingControlPolicy.COLLAPSED_ICON_SIZE_DP), dp(FloatingControlPolicy.COLLAPSED_ICON_SIZE_DP), Gravity.CENTER))
            }
            scanControl = touchTarget
            button.addView(touchTarget, FrameLayout.LayoutParams(dp(FloatingControlPolicy.COLLAPSED_TOUCH_SIZE_DP), dp(FloatingControlPolicy.COLLAPSED_TOUCH_SIZE_DP)))
            return
        }

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            clipToPadding = false
        }
        val scan = TextView(this).apply {
            text = "Scan"
            textSize = 14f
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            contentDescription = "Capture this screen"
            background = circle(SCAN_COLOR)
            elevation = dp(5).toFloat()
            setOnTouchListener(::handleScanTouch)
            setOnClickListener { onScanControlTapped() }
        }
        val close = FrameLayout(this).apply {
            contentDescription = "Close floating scan button"
            isClickable = true
            background = circle(CLOSE_SURFACE)
            elevation = dp(4).toFloat()
            setOnClickListener { stopSelf() }
            addView(CrossGlyphView(this@OverlayService), FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER))
        }
        scanControl = scan
        row.addView(scan, LinearLayout.LayoutParams(dp(FloatingControlPolicy.EXPANDED_SCAN_SIZE_DP), dp(FloatingControlPolicy.EXPANDED_SCAN_SIZE_DP)))
        row.addView(close, LinearLayout.LayoutParams(dp(FloatingControlPolicy.CLOSE_SIZE_DP), dp(FloatingControlPolicy.CLOSE_SIZE_DP)).apply {
            marginStart = dp(FloatingControlPolicy.CONTROL_GAP_DP)
        })
        button.addView(row)
    }

    private fun circle(color: Int) = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
        setStroke(dp(1), Color.argb(45, 255, 255, 255))
    }

    private fun onScanControlTapped() {
        if (!isExpanded) {
            setExpanded(true)
            return
        }
        setExpanded(false)
        if (sessionReady && CaptureService.isSessionReady) requestCapture()
        else launchConsent()
    }

    private fun requestCapture() {
        if (!buttonAttached) return
        button.visibility = View.INVISIBLE
        startService(Intent(this, CaptureService::class.java)
            .setAction(CaptureService.ACTION_SCAN)
            .putExtra(CaptureService.EXTRA_SCAN_RESULT_RECEIVER, scanResultReceiver()))
    }

    private fun scanResultReceiver() = object : ResultReceiver(handler) {
        override fun onReceiveResult(resultCode: Int, resultData: android.os.Bundle?) {
            val outcome = resultData?.getString(CaptureService.EXTRA_OUTCOME)
                ?: CaptureOutcome.entries.getOrNull(resultCode)?.name
                ?: CaptureOutcome.CAPTURE_ERROR.name
            val captureOutcome = runCatching { CaptureOutcome.valueOf(outcome) }.getOrDefault(CaptureOutcome.CAPTURE_ERROR)
            if (captureOutcome == CaptureOutcome.SESSION_READY) return
            if (captureOutcome == CaptureOutcome.SESSION_ENDED) {
                sessionReady = false
                showCollapsed()
                return
            }
            showCollapsed()
            if (captureOutcome == CaptureOutcome.NO_TEXT_FOUND ||
                (captureOutcome == CaptureOutcome.CAPTURE_BLOCKED && !BuildConfig.DEBUG)
            ) {
                Toast.makeText(this@OverlayService, "Couldn't scan this screen. Try another screen.", Toast.LENGTH_SHORT).show()
                return
            }
            if (captureOutcome == CaptureOutcome.SERVER_ANALYSIS_COMPLETE ||
                captureOutcome == CaptureOutcome.SERVER_ANALYSIS_ERROR ||
                captureOutcome == CaptureOutcome.PRIVACY_BLOCKED || BuildConfig.DEBUG
            ) {
                startActivity(Intent(this@OverlayService, CaptureDebugActivity::class.java)
                    .putExtra(CaptureService.EXTRA_OUTCOME, outcome)
                    .putExtra(CaptureService.EXTRA_SERVER_RESPONSE, resultData?.getString(CaptureService.EXTRA_SERVER_RESPONSE))
                    .putExtra(CaptureService.EXTRA_SERVER_ERROR, resultData?.getString(CaptureService.EXTRA_SERVER_ERROR))
                    .putExtra(CaptureService.EXTRA_FAILURE_REASON, resultData?.getString(CaptureService.EXTRA_FAILURE_REASON))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } else if (outcome == CaptureOutcome.CAPTURE_TIMEOUT.name || outcome == CaptureOutcome.CAPTURE_ERROR.name) {
                Toast.makeText(this@OverlayService, "Screen capture didn't finish. Try again.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun launchConsent() {
        waitingForScanAfterConsent = true
        if (buttonAttached) {
            setExpanded(false)
            button.visibility = View.INVISIBLE
        }
        val consentIntent = Intent(this, ConsentActivity::class.java)
            .putExtra(CaptureService.EXTRA_SCAN_RESULT_RECEIVER, scanResultReceiver())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(consentIntent)
        } catch (_: android.content.ActivityNotFoundException) {
            waitingForScanAfterConsent = false
            if (buttonAttached) button.visibility = View.VISIBLE
            Toast.makeText(this, "Screen capture could not be started.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun setExpanded(expanded: Boolean) {
        if (!::button.isInitialized) return
        if (isExpanded == expanded) return
        val window = params ?: return
        val anchor = OverlayPositionPolicy.anchorFor(window.x, window.y, screenWidth(), screenHeight(), window.width, window.height)
        handler.removeCallbacks(collapseMenu)
        button.animate().cancel()
        configureControls(expanded)
        window.width = dp(if (expanded) FloatingControlPolicy.expandedWidthDp() else FloatingControlPolicy.COLLAPSED_TOUCH_SIZE_DP)
        window.height = dp(if (expanded) FloatingControlPolicy.EXPANDED_SCAN_SIZE_DP else FloatingControlPolicy.COLLAPSED_TOUCH_SIZE_DP)
        val position = OverlayPositionPolicy.positionFor(anchor, screenWidth(), screenHeight(), window.width, window.height)
        window.x = position.x
        window.y = position.y
        if (buttonAttached) {
            updateView()
            button.alpha = 0.82f
            button.scaleX = 0.94f
            button.scaleY = 0.94f
            button.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(CONTROL_TRANSITION_MS)
                .setInterpolator(DecelerateInterpolator(1.7f))
                .start()
        }
        if (expanded) handler.postDelayed(collapseMenu, FloatingControlPolicy.AUTO_COLLAPSE_DELAY_MS)
    }

    private fun showCollapsed() {
        waitingForScanAfterConsent = false
        if (!buttonAttached) return
        setExpanded(false)
        button.visibility = View.VISIBLE
    }

    private fun handleScanTouch(view: View, event: MotionEvent): Boolean {
        val window = params ?: return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                snapAnimator?.cancel()
                view.animate().cancel()
                view.animate().scaleX(0.94f).scaleY(0.94f).setDuration(PRESS_ANIMATION_MS).start()
                handler.removeCallbacks(collapseMenu)
                downRawX = event.rawX
                downRawY = event.rawY
                downX = window.x
                downY = window.y
                dragging = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = (event.rawX - downRawX).toInt()
                val dy = (event.rawY - downRawY).toInt()
                if (!dragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                    dragging = true
                    view.animate().cancel()
                    view.animate().scaleX(1f).scaleY(1f).setDuration(PRESS_ANIMATION_MS).start()
                }
                if (dragging) {
                    window.x = (downX + dx).coerceIn(0, (screenWidth() - window.width).coerceAtLeast(0))
                    window.y = (downY + dy).coerceIn(0, (screenHeight() - window.height).coerceAtLeast(0))
                    updateView()
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                view.animate().cancel()
                view.animate().scaleX(1f).scaleY(1f).setDuration(PRESS_ANIMATION_MS).start()
                if (dragging) {
                    snapAndSavePosition()
                    if (isExpanded) handler.postDelayed(collapseMenu, FloatingControlPolicy.AUTO_COLLAPSE_DELAY_MS)
                } else {
                    view.performClick()
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                view.animate().cancel()
                view.animate().scaleX(1f).scaleY(1f).setDuration(PRESS_ANIMATION_MS).start()
                if (dragging) snapAndSavePosition()
                if (isExpanded) handler.postDelayed(collapseMenu, FloatingControlPolicy.AUTO_COLLAPSE_DELAY_MS)
                return true
            }
        }
        return false
    }

    private fun snapAndSavePosition() {
        val window = params ?: return
        val anchor = OverlayPositionPolicy.anchorFor(window.x, window.y, screenWidth(), screenHeight(), window.width, window.height)
        val snapped = OverlayPositionPolicy.positionFor(anchor, screenWidth(), screenHeight(), window.width, window.height)
        saveAnchor(anchor)
        snapAnimator?.cancel()
        val startX = window.x
        val startY = window.y
        if (startX == snapped.x && startY == snapped.y) return
        snapAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = SNAP_ANIMATION_MS
            interpolator = DecelerateInterpolator(1.8f)
            addUpdateListener { animator ->
                val fraction = animator.animatedValue as Float
                window.x = (startX + (snapped.x - startX) * fraction).roundToInt()
                window.y = (startY + (snapped.y - startY) * fraction).roundToInt()
                updateView()
            }
            start()
        }
    }

    private fun restorePosition() {
        val window = params ?: return
        if (!buttonAttached) return
        val position = OverlayPositionPolicy.positionFor(savedAnchor(), screenWidth(), screenHeight(), window.width, window.height)
        window.x = position.x
        window.y = position.y
        updateView()
    }

    private fun updateView() {
        val window = params ?: return
        try {
            windowManager.updateViewLayout(button, window)
        } catch (_: IllegalArgumentException) {
            buttonAttached = false
        }
    }

    private fun stopCaptureSession() {
        runCatching { stopService(Intent(this, CaptureService::class.java)) }
    }

    private fun savedAnchor(): OverlayPositionPolicy.Anchor {
        val preferences = getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        val edge = runCatching { OverlayPositionPolicy.Edge.valueOf(preferences.getString(KEY_EDGE, null) ?: "RIGHT") }
            .getOrDefault(OverlayPositionPolicy.Edge.RIGHT)
        return OverlayPositionPolicy.Anchor(edge, preferences.getFloat(KEY_VERTICAL_FRACTION, DEFAULT_VERTICAL_FRACTION))
    }

    private fun saveAnchor(anchor: OverlayPositionPolicy.Anchor) {
        getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit()
            .putString(KEY_EDGE, anchor.edge.name)
            .putFloat(KEY_VERTICAL_FRACTION, anchor.verticalFraction)
            .apply()
    }

    @Suppress("DEPRECATION")
    private fun screenWidth(): Int = displayMetrics().widthPixels

    @Suppress("DEPRECATION")
    private fun screenHeight(): Int = displayMetrics().heightPixels

    @Suppress("DEPRECATION")
    private fun displayMetrics(): DisplayMetrics = DisplayMetrics().also { metrics ->
        (getSystemService(WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Floating scan button", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Keeps the floating scan button available over other apps."
                setShowBadge(false)
            }
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        restorePosition()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        snapAnimator?.cancel()
        if (::button.isInitialized) button.animate().cancel()
        displayManager.unregisterDisplayListener(displayListener)
        stopCaptureSession()
        if (buttonAttached) runCatching { windowManager.removeView(button) }
        buttonAttached = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        isRunning = false
        sessionReady = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private inner class OverlayRoot(context: Context, private val onOutsideTap: () -> Unit) : FrameLayout(context) {
        override fun dispatchTouchEvent(event: MotionEvent): Boolean {
            if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                onOutsideTap()
                return true
            }
            return super.dispatchTouchEvent(event)
        }
    }

    private inner class ScanGlyphView(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = dp(2).toFloat()
            strokeCap = Paint.Cap.ROUND
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val inset = dp(2).toFloat()
            val edge = width - inset
            val length = width * 0.26f
            canvas.drawLine(inset, inset, inset + length, inset, paint)
            canvas.drawLine(inset, inset, inset, inset + length, paint)
            canvas.drawLine(edge - length, inset, edge, inset, paint)
            canvas.drawLine(edge, inset, edge, inset + length, paint)
            canvas.drawLine(inset, edge - length, inset, edge, paint)
            canvas.drawLine(inset, edge, inset + length, edge, paint)
            canvas.drawLine(edge - length, edge, edge, edge, paint)
            canvas.drawLine(edge, edge - length, edge, edge, paint)
            canvas.drawLine(width * .28f, height * .5f, width * .72f, height * .5f, paint)
        }
    }

    private inner class CrossGlyphView(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_COLOR
            style = Paint.Style.STROKE
            strokeWidth = dp(2).toFloat()
            strokeCap = Paint.Cap.ROUND
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val inset = width * .22f
            canvas.drawLine(inset, inset, width - inset, height - inset, paint)
            canvas.drawLine(width - inset, inset, inset, height - inset, paint)
        }
    }

    companion object {
        @Volatile
        var isRunning: Boolean = false
            private set

        const val ACTION_START = "com.derne.scamchecker.overlay.START"
        const val ACTION_STOP = "com.derne.scamchecker.overlay.STOP"
        const val ACTION_RESTORE = "com.derne.scamchecker.overlay.RESTORE"
        const val ACTION_SCAN_FINISHED = "com.derne.scamchecker.overlay.SCAN_FINISHED"
        const val ACTION_CONSENT_CANCELLED = "com.derne.scamchecker.overlay.CONSENT_CANCELLED"
        const val ACTION_SESSION_READY = "com.derne.scamchecker.overlay.SESSION_READY"
        const val ACTION_SESSION_ENDED = "com.derne.scamchecker.overlay.SESSION_ENDED"
        private const val CHANNEL_ID = "floating_scan_button"
        private const val NOTIFICATION_ID = 3021
        private const val COLLAPSED_COLOR = 0xCC30383B.toInt()
        private const val SCAN_COLOR = 0xFF30383B.toInt()
        private const val CLOSE_SURFACE = 0xFFF1F2F2.toInt()
        private const val INK_COLOR = 0xFF30383B.toInt()
        private const val PREFERENCES = "floating_button_position"
        private const val KEY_EDGE = "edge"
        private const val KEY_VERTICAL_FRACTION = "vertical_fraction"
        private const val DEFAULT_VERTICAL_FRACTION = 0.5f
        private const val PRESS_ANIMATION_MS = 100L
        private const val CONTROL_TRANSITION_MS = 180L
        private const val SNAP_ANIMATION_MS = 240L
    }
}
