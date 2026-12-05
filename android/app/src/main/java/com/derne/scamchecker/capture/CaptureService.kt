package com.derne.scamchecker.capture

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ResultReceiver
import android.os.SystemClock
import android.util.Log
import com.derne.scamchecker.R
import com.derne.scamchecker.ocr.MlKitOcrEngine
import com.derne.scamchecker.ocr.OcrEngine
import com.derne.scamchecker.ocr.ScreenProtectionTextPolicy
import com.derne.scamchecker.overlay.OverlayService
import com.derne.scamchecker.pipeline.ScanPipeline
import com.derne.scamchecker.pipeline.ScanApiClient
import com.derne.scamchecker.privacy.GateResult
import com.derne.scamchecker.privacy.PrivacyGate

/** Keeps one user-consented projection session alive and captures a fresh frame per tap. */
class CaptureService : Service() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ocrEngineLazy = lazy { MlKitOcrEngine() }
    private val ocrEngine: OcrEngine by ocrEngineLazy
    private var capturer: ScreenCapturer? = null
    private var sessionReceiver: ResultReceiver? = null
    private var pendingScanReceiver: ResultReceiver? = null
    private var scanInFlight = false
    private var sessionEnded = false
    private var scanAfterReady = false
    private var scanStartedAtMs = 0L
    private var currentOcrBlockCount = 0

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSession()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_SCAN) {
            handleScan(resultReceiverFrom(intent))
            return START_NOT_STICKY
        }
        if (intent?.action != ACTION_START) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        val receiver = resultReceiverFrom(intent)
        if (capturer != null && isSessionReady) {
            receiver?.sendOutcome(CaptureOutcome.SESSION_READY)
            if (intent.getBooleanExtra(EXTRA_SCAN_AFTER_READY, false)) handleScan(receiver)
            return START_NOT_STICKY
        }
        sessionEnded = false
        sessionReceiver = receiver
        scanAfterReady = intent.getBooleanExtra(EXTRA_SCAN_AFTER_READY, false)
        startAsForegroundService()
        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Int.MIN_VALUE)
        val resultData = captureDataFrom(intent)
        if (resultCode != RESULT_OK || resultData == null) {
            endSession(CaptureOutcome.CAPTURE_ERROR)
            return START_NOT_STICKY
        }
        try {
            val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val projection = manager.getMediaProjection(resultCode, resultData)
                ?: return endSession(CaptureOutcome.CAPTURE_ERROR).let { START_NOT_STICKY }
            capturer = ScreenCapturer(this, projection, mainHandler, ::onProjectionReady, ::onProjectionEnded)
            capturer?.start()
        } catch (_: SecurityException) {
            endSession(CaptureOutcome.CAPTURE_ERROR)
        } catch (_: RuntimeException) {
            endSession(CaptureOutcome.CAPTURE_ERROR)
        }
        return START_NOT_STICKY
    }

    private fun onProjectionReady() {
        if (sessionEnded) return
        isSessionReady = true
        Log.i(TAG, "outcome=${CaptureOutcome.SESSION_READY.name} ocrBlockCount=0 elapsedMs=0")
        sendOverlayAction(OverlayService.ACTION_SESSION_READY)
        val receiver = sessionReceiver
        sessionReceiver = null
        receiver?.sendOutcome(CaptureOutcome.SESSION_READY)
        if (!scanAfterReady) return
        scanAfterReady = false
        handleScan(receiver)
    }

    private fun handleScan(receiver: ResultReceiver?) {
        if (!isSessionReady || capturer == null) {
            Log.i(TAG, "outcome=${CaptureOutcome.SESSION_ENDED.name} ocrBlockCount=0 elapsedMs=0")
            receiver?.sendOutcome(CaptureOutcome.SESSION_ENDED)
            return
        }
        if (scanInFlight) {
            receiver?.sendOutcome(CaptureOutcome.CAPTURE_ERROR)
            return
        }
        scanInFlight = true
        pendingScanReceiver = receiver
        currentOcrBlockCount = 0
        scanStartedAtMs = SystemClock.elapsedRealtime()
        val accepted = capturer?.requestScan { result -> onFrameCaptured(result, receiver) } == true
        if (!accepted) finishScan(CaptureOutcome.CAPTURE_ERROR, receiver)
    }

    private fun onFrameCaptured(result: FrameCaptureResult, receiver: ResultReceiver?) {
        when (result) {
            is FrameCaptureResult.Captured -> {
                val started = SystemClock.elapsedRealtime()
                ocrEngine.recognize(result.bitmap) { ocrResult ->
                    val completed = SystemClock.elapsedRealtime()
                    val captureToOcrMs = (completed - scanStartedAtMs).coerceAtLeast(0L)
                    val ocrMs = (completed - started).coerceAtLeast(0L)
                    val width = result.bitmap.width
                    val height = result.bitmap.height
                    if (!result.bitmap.isRecycled) result.bitmap.recycle()
                    Log.i(TAG, "captureToOcrMs=$captureToOcrMs ocrMs=$ocrMs")
                    mainHandler.post {
                        var failureReason: String? = null
                        val outcome = if (ocrResult.isFailure) {
                            CaptureOutcome.OCR_ERROR
                        } else {
                            val recognized = ocrResult.getOrThrow()
                            currentOcrBlockCount = recognized.blocks.size
                            val rawText = recognized.blocks.joinToString("\n") { it.text }.trim()
                            when {
                                ScreenProtectionTextPolicy.isProtectionWarning(rawText) -> {
                                    failureReason = "PROTECTION_WARNING_TEXT"
                                    CaptureOutcome.CAPTURE_BLOCKED
                                }
                                recognized.blocks.none { it.text.isNotBlank() } -> CaptureOutcome.NO_TEXT_FOUND
                                else -> {
                                    val message = try {
                                        ScanPipeline.process(recognized, width, height)
                                    } catch (_: Exception) {
                                        null
                                    }
                                    if (message == null) {
                                        CaptureOutcome.OCR_ERROR
                                    } else {
                                        when (val gate = PrivacyGate.approve(message)) {
                                            is GateResult.Blocked -> finishScan(
                                                CaptureOutcome.PRIVACY_BLOCKED,
                                                receiver,
                                                failureReason = gate.report.violations.joinToString(",") { it.name }
                                            )
                                            is GateResult.Approved -> {
                                                val approvedMessage = gate.message.message
                                                OcrDebugStore.publish(
                                                    OcrDebugResult(approvedMessage, recognized.language, recognized.averageConfidence,
                                                        recognized.blocks.size, captureToOcrMs, ocrMs, recognized.containsKannada)
                                                )
                                                ScanApiClient.submit(this@CaptureService, gate.message) { response ->
                                                    response.onSuccess { json ->
                                                        finishScan(CaptureOutcome.SERVER_ANALYSIS_COMPLETE, receiver, serverResponse = json)
                                                    }.onFailure { error ->
                                                        finishScan(
                                                            CaptureOutcome.SERVER_ANALYSIS_ERROR,
                                                            receiver,
                                                            serverError = error.message ?: "Could not reach the Scamly server."
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        return@post
                                    }
                                }
                            }
                        }
                        finishScan(outcome, receiver, failureReason = failureReason)
                    }
                }
            }
            FrameCaptureResult.Blocked -> finishScan(
                CaptureOutcome.CAPTURE_BLOCKED, receiver, failureReason = "UNIFORM_NEAR_BLACK_FRAME"
            )
            FrameCaptureResult.TimedOut -> finishScan(CaptureOutcome.CAPTURE_TIMEOUT, receiver)
            FrameCaptureResult.Failed -> finishScan(CaptureOutcome.CAPTURE_ERROR, receiver)
        }
    }

    private fun onProjectionEnded() {
        if (!sessionEnded) endSession(CaptureOutcome.SESSION_ENDED)
    }

    private fun finishScan(
        outcome: CaptureOutcome,
        receiver: ResultReceiver?,
        serverResponse: String? = null,
        serverError: String? = null,
        failureReason: String? = null
    ) {
        if (!scanInFlight) return
        scanInFlight = false
        pendingScanReceiver = null
        val elapsedMs = (SystemClock.elapsedRealtime() - scanStartedAtMs).coerceAtLeast(0L)
        Log.i(TAG, "outcome=${outcome.name} ocrBlockCount=$currentOcrBlockCount elapsedMs=$elapsedMs")
        receiver?.sendOutcome(outcome, serverResponse, serverError, failureReason)
        runCatching { startService(Intent(this, OverlayService::class.java).setAction(OverlayService.ACTION_SCAN_FINISHED)) }
    }

    private fun stopSession() = endSession(CaptureOutcome.SESSION_ENDED)

    private fun endSession(outcome: CaptureOutcome) {
        if (sessionEnded) return
        sessionEnded = true
        isSessionReady = false
        val scanWasInFlight = scanInFlight
        if (!scanWasInFlight) Log.i(TAG, "outcome=${outcome.name} ocrBlockCount=$currentOcrBlockCount elapsedMs=0")
        scanInFlight = false
        scanAfterReady = false
        if (scanWasInFlight) pendingScanReceiver?.sendOutcome(outcome)
        pendingScanReceiver = null
        sessionReceiver?.sendOutcome(outcome)
        sessionReceiver = null
        val activeCapturer = capturer
        capturer = null
        activeCapturer?.close()
        sendOverlayAction(OverlayService.ACTION_SESSION_ENDED)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startAsForegroundService() {
        val stopIntent = Intent(this, CaptureService::class.java).setAction(ACTION_STOP)
        val stopPendingIntent = PendingIntent.getService(this, NOTIFICATION_ID, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_scan)
            .setContentTitle("Screen capture is active")
            .setContentText("Screenshots stay on your phone; redacted text is sent for analysis.")
            .setCategory(Notification.CATEGORY_SERVICE).setOngoing(true)
            .addAction(Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel, "Stop scan", stopPendingIntent).build())
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else startForeground(NOTIFICATION_ID, notification)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Screen capture", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shown while an approved screen capture session is active."
                setShowBadge(false)
            }
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }

    private fun sendOverlayAction(action: String) {
        runCatching { startService(Intent(this, OverlayService::class.java).setAction(action)) }
    }

    @Suppress("DEPRECATION")
    private fun captureDataFrom(intent: Intent): Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
        intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java) else intent.getParcelableExtra(EXTRA_RESULT_DATA)

    @Suppress("DEPRECATION")
    private fun resultReceiverFrom(intent: Intent): ResultReceiver? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
        intent.getParcelableExtra(EXTRA_SCAN_RESULT_RECEIVER, ResultReceiver::class.java) else intent.getParcelableExtra(EXTRA_SCAN_RESULT_RECEIVER)

    override fun onDestroy() {
        sessionEnded = true
        isSessionReady = false
        capturer?.close()
        capturer = null
        if (ocrEngineLazy.isInitialized()) ocrEngine.close()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ResultReceiver.sendOutcome(
        outcome: CaptureOutcome,
        serverResponse: String? = null,
        serverError: String? = null,
        failureReason: String? = null
    ) {
        send(outcome.ordinal, Bundle().apply {
            putString(EXTRA_OUTCOME, outcome.name)
            serverResponse?.let { putString(EXTRA_SERVER_RESPONSE, it) }
            serverError?.let { putString(EXTRA_SERVER_ERROR, it) }
            failureReason?.let { putString(EXTRA_FAILURE_REASON, it) }
        })
    }

    companion object {
        @Volatile var isSessionReady: Boolean = false
            private set
        const val ACTION_START = "com.derne.scamchecker.capture.START_SESSION"
        const val ACTION_SCAN = "com.derne.scamchecker.capture.SCAN"
        const val ACTION_STOP = "com.derne.scamchecker.capture.STOP_SESSION"
        const val EXTRA_RESULT_CODE = "capture_result_code"
        const val EXTRA_RESULT_DATA = "capture_result_data"
        const val EXTRA_SCAN_RESULT_RECEIVER = "capture_scan_result_receiver"
        const val EXTRA_SCAN_AFTER_READY = "capture_scan_after_ready"
        const val EXTRA_OUTCOME = "capture_outcome"
        const val EXTRA_SERVER_RESPONSE = "capture_server_response"
        const val EXTRA_SERVER_ERROR = "capture_server_error"
        const val EXTRA_FAILURE_REASON = "capture_failure_reason"
        private const val TAG = "ScamCheckerTiming"
        private const val CHANNEL_ID = "capture_session"
        private const val NOTIFICATION_ID = 3022
        private const val RESULT_OK = -1
    }
}
