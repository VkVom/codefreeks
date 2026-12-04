package com.derne.scamchecker.capture

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.os.Build
import android.os.Handler
import android.util.DisplayMetrics
import android.view.WindowInsets
import android.view.WindowManager

internal sealed interface FrameCaptureResult {
    data class Captured(val bitmap: Bitmap) : FrameCaptureResult
    data object Blocked : FrameCaptureResult
    data object TimedOut : FrameCaptureResult
    data object Failed : FrameCaptureResult
}

/** Owns one consented MediaProjection and VirtualDisplay; each request returns one fresh frame. */
internal class ScreenCapturer(
    private val context: Context,
    private val projection: MediaProjection,
    private val handler: Handler,
    private val onSessionReady: () -> Unit,
    private val onSessionEnded: () -> Unit
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val detector = BlankFrameDetector()
    private var imageReader: ImageReader? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var latestImage: Image? = null
    private var ended = false
    private var ready = false
    private var currentWidth = 0
    private var currentHeight = 0
    private var densityDpi = 0
    private var consecutiveProtectedFrames = 0
    private var pendingScan: ((FrameCaptureResult) -> Unit)? = null
    private var frameSequence = 0L
    private var scanRequestSequence = Long.MAX_VALUE
    private var scanSettleDelayComplete = false

    private val scanDelay = Runnable {
        if (ended || pendingScan == null) return@Runnable
        scanSettleDelayComplete = true
        val freshImage = latestImage
        if (freshImage != null && FreshFramePolicy.shouldProcess(frameSequence, scanRequestSequence, true)) {
            processPendingImage(freshImage)
        }
    }
    private val scanTimeout = Runnable { finishPendingScan(FrameCaptureResult.TimedOut) }

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            endSession(stopProjection = false)
        }

        override fun onCapturedContentResize(width: Int, height: Int) {
            if (width > 0 && height > 0 && !ended) handler.post { resizeCapturedContent(width, height) }
        }
    }

    private val imageListener = ImageReader.OnImageAvailableListener { reader ->
        latestImage?.close()
        latestImage = null
        val image = try {
            reader.acquireLatestImage()
        } catch (_: IllegalStateException) {
            null
        } ?: return@OnImageAvailableListener
        latestImage = image
        frameSequence++
        if (pendingScan != null && FreshFramePolicy.shouldProcess(frameSequence, scanRequestSequence, scanSettleDelayComplete)) {
            processPendingImage(image)
        }
    }

    fun start() {
        projection.registerCallback(projectionCallback, handler)
        val metrics = displayMetrics()
        currentWidth = metrics.widthPixels
        currentHeight = metrics.heightPixels
        densityDpi = metrics.densityDpi
        cropInsets = systemInsets()
        imageReader = createReader(currentWidth, currentHeight)
        handler.postDelayed({
            if (ended) return@postDelayed
            val surface = imageReader?.surface ?: return@postDelayed
            try {
                virtualDisplay = projection.createVirtualDisplay(
                    "ScamCheckerCaptureSession",
                    currentWidth,
                    currentHeight,
                    densityDpi,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                    surface,
                    null,
                    handler
                ) ?: run {
                    endSession(stopProjection = true)
                    return@postDelayed
                }
                ready = true
                onSessionReady()
            } catch (_: RuntimeException) {
                endSession(stopProjection = true)
            }
        }, CONSENT_DIALOG_SETTLE_MS)
    }

    fun requestScan(onResult: (FrameCaptureResult) -> Unit): Boolean {
        if (ended || !ready || pendingScan != null) return false
        pendingScan = onResult
        consecutiveProtectedFrames = 0
        latestImage?.close()
        latestImage = null
        runCatching { imageReader?.acquireLatestImage()?.close() }
        scanRequestSequence = frameSequence
        scanSettleDelayComplete = false
        handler.removeCallbacks(scanDelay)
        handler.removeCallbacks(scanTimeout)
        handler.postDelayed(scanDelay, FRESH_FRAME_DELAY_MS)
        handler.postDelayed(scanTimeout, FRAME_TIMEOUT_MS)
        return true
    }

    private fun processPendingImage(image: Image) {
        latestImage = null
        val result = image.use(::classifyFrame)
        when (result) {
            is FrameCaptureResult.Captured -> finishPendingScan(result)
            FrameCaptureResult.Blocked -> {
                consecutiveProtectedFrames++
                if (consecutiveProtectedFrames >= REQUIRED_PROTECTED_FRAMES) finishPendingScan(result)
            }
            FrameCaptureResult.TimedOut, FrameCaptureResult.Failed -> finishPendingScan(result)
        }
    }

    private fun classifyFrame(image: Image): FrameCaptureResult {
        val bitmap = bitmapFromImage(image) ?: return FrameCaptureResult.Failed
        if (detector.isProtected(bitmap)) {
            bitmap.recycle()
            return FrameCaptureResult.Blocked
        }
        return FrameCaptureResult.Captured(bitmap)
    }

    private fun bitmapFromImage(image: Image): Bitmap? {
        return try {
            val plane = image.planes.firstOrNull() ?: return null
            val width = image.width
            val height = image.height
            val pixelStride = plane.pixelStride
            if (pixelStride <= 0) return null
            val paddedWidth = plane.rowStride / pixelStride
            if (paddedWidth < width) return null
            val padded = Bitmap.createBitmap(paddedWidth, height, Bitmap.Config.ARGB_8888)
            padded.copyPixelsFromBuffer(plane.buffer)
            val unpadded = if (paddedWidth == width) padded else {
                Bitmap.createBitmap(padded, 0, 0, width, height).also { padded.recycle() }
            }
            cropSystemBars(unpadded)
        } catch (_: RuntimeException) {
            null
        }
    }

    private fun cropSystemBars(frame: Bitmap): Bitmap {
        val insets = if (frame.width == currentWidth && frame.height == currentHeight) cropInsets else Insets(0, 0, 0, 0)
        val rect = CaptureCropPolicy.cropRect(frame.width, frame.height, insets.left, insets.top, insets.right, insets.bottom)
        if (rect.left == 0 && rect.top == 0 && rect.width == frame.width && rect.height == frame.height) return frame
        return Bitmap.createBitmap(frame, rect.left, rect.top, rect.width, rect.height).also { frame.recycle() }
    }

    private fun finishPendingScan(result: FrameCaptureResult) {
        handler.removeCallbacks(scanDelay)
        handler.removeCallbacks(scanTimeout)
        val callback = pendingScan
        pendingScan = null
        scanRequestSequence = Long.MAX_VALUE
        scanSettleDelayComplete = false
        latestImage?.close()
        latestImage = null
        callback?.invoke(result)
    }

    private fun resizeCapturedContent(width: Int, height: Int) {
        if (ended || (width == currentWidth && height == currentHeight)) return
        val replacement = try {
            createReader(width, height)
        } catch (_: RuntimeException) {
            endSession(stopProjection = true)
            return
        }
        latestImage?.close()
        latestImage = null
        val previous = imageReader
        imageReader = replacement
        currentWidth = width
        currentHeight = height
        densityDpi = displayMetrics().densityDpi
        val display = displayMetrics()
        cropInsets = if (width == display.widthPixels && height == display.heightPixels) systemInsets() else Insets(0, 0, 0, 0)
        virtualDisplay?.let {
            it.resize(width, height, densityDpi)
            it.setSurface(replacement.surface)
        }
        previous?.setOnImageAvailableListener(null, null)
        previous?.close()
    }

    private fun createReader(width: Int, height: Int): ImageReader =
        ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, MAX_IMAGES).also {
            it.setOnImageAvailableListener(imageListener, handler)
        }

    fun close() = endSession(stopProjection = true)

    private fun endSession(stopProjection: Boolean) {
        if (ended) return
        ended = true
        ready = false
        finishPendingScan(FrameCaptureResult.Failed)
        latestImage?.close()
        latestImage = null
        onSessionEnded()
        imageReader?.setOnImageAvailableListener(null, null)
        imageReader?.close()
        imageReader = null
        virtualDisplay?.release()
        virtualDisplay = null
        runCatching { projection.unregisterCallback(projectionCallback) }
        if (stopProjection) runCatching { projection.stop() }
    }

    @Suppress("DEPRECATION")
    private fun displayMetrics(): DisplayMetrics = DisplayMetrics().also { metrics ->
        windowManager.defaultDisplay.getRealMetrics(metrics)
    }

    private fun systemInsets(): Insets {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = windowManager.maximumWindowMetrics
            val insets = metrics.windowInsets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            return Insets(insets.left, insets.top, insets.right, insets.bottom)
        }
        return Insets(0, systemDimension("status_bar_height"), 0, systemDimension("navigation_bar_height"))
    }

    private fun systemDimension(name: String): Int {
        val id = context.resources.getIdentifier(name, "dimen", "android")
        return if (id == 0) 0 else context.resources.getDimensionPixelSize(id)
    }

    private var cropInsets = Insets(0, 0, 0, 0)
    private data class Insets(val left: Int, val top: Int, val right: Int, val bottom: Int)

    private companion object {
        const val CONSENT_DIALOG_SETTLE_MS = 250L
        const val FRESH_FRAME_DELAY_MS = 180L
        const val FRAME_TIMEOUT_MS = 3_000L
        const val REQUIRED_PROTECTED_FRAMES = 3
        const val MAX_IMAGES = 2
    }
}
