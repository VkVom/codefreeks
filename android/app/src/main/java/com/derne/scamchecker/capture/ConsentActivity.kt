package com.derne.scamchecker.capture

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.ResultReceiver
import android.widget.Toast
import com.derne.scamchecker.overlay.OverlayService

/** Transparent activity required because Android only permits an activity to request capture consent. */
class ConsentActivity : Activity() {
    private var captureStarted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return
        val projectionManager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        // Android 14+ defaults to the system picker for one app or the whole display.
        startActivityForResult(projectionManager.createScreenCaptureIntent(), REQUEST_CAPTURE)
    }

    @Deprecated("Android delivers the system capture consent result through this activity callback.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_CAPTURE) return
        if (resultCode != RESULT_OK || data == null) {
            notifyOverlay(OverlayService.ACTION_CONSENT_CANCELLED)
            finish()
            return
        }

        val serviceIntent = Intent(this, CaptureService::class.java)
            .setAction(CaptureService.ACTION_START)
            .putExtra(CaptureService.EXTRA_RESULT_CODE, resultCode)
            .putExtra(CaptureService.EXTRA_RESULT_DATA, data)
            .putExtra(CaptureService.EXTRA_SCAN_RESULT_RECEIVER, scanResultReceiverFromIntent())
            .putExtra(CaptureService.EXTRA_SCAN_AFTER_READY, true)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(serviceIntent) else startService(serviceIntent)
            captureStarted = true
            // Returning to the target app before the first frame prevents this consent activity from being captured.
            finish()
        } catch (_: RuntimeException) {
            restoreFloatingButton()
            Toast.makeText(this, "Screen capture couldn't start. Try again.", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    override fun onDestroy() {
        if (!captureStarted) restoreFloatingButton()
        super.onDestroy()
    }

    private fun restoreFloatingButton() {
        notifyOverlay(OverlayService.ACTION_CONSENT_CANCELLED)
    }

    private fun notifyOverlay(action: String) {
        runCatching { startService(Intent(this, OverlayService::class.java).setAction(action)) }
    }

    @Suppress("DEPRECATION")
    private fun scanResultReceiverFromIntent(): ResultReceiver? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        intent.getParcelableExtra(CaptureService.EXTRA_SCAN_RESULT_RECEIVER, ResultReceiver::class.java)
    } else intent.getParcelableExtra(CaptureService.EXTRA_SCAN_RESULT_RECEIVER)

    companion object {
        private const val REQUEST_CAPTURE = 5201
    }
}
