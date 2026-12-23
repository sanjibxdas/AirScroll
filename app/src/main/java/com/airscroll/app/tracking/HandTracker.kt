package com.airscroll.app.tracking

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import androidx.camera.core.ImageProxy
import com.airscroll.app.gesture.HandFrame
import com.airscroll.app.gesture.Point2D
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.ImageProcessingOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Wraps MediaPipe HandLandmarker in LIVE_STREAM mode with:
 * - Android Go / Unisoc safe delegate selection (CPU XNNPACK avoids Mali-G57 GLES crashes)
 * - Zero-allocation reusable bitmaps & row scratch buffer
 * - Configurable FPS cap throttling for cool, low-RAM background execution
 * - Synchronized native lifecycle + watchdog so callbacks can never deadlock or UAF
 */
class HandTracker(
    private val context: Context,
    private val onResult: (handFrame: HandFrame?, fps: Int, delegateName: String) -> Unit,
    private val onError: (String) -> Unit
) {
    private val landmarkerLock = Any()
    private var handLandmarker: HandLandmarker? = null
    private var delegateName: String = "CPU"
    private val isProcessing = AtomicBoolean(false)
    private val isClosed = AtomicBoolean(false)

    @Volatile
    private var mirrorHorizontally: Boolean = true

    @Volatile
    private var minFrameIntervalMs: Long = 0L

    private var lastDispatchedWallMs: Long = 0L
    private var lastAcceptedFrameMs: Long = 0L
    private var lastTimestampMs: Long = 0L

    private var frameCounter = 0
    private var fpsWindowStartMs = SystemClock.elapsedRealtime()
    private var currentFps = 0

    private var reusableBitmap: Bitmap? = null
    private var paddedBitmap: Bitmap? = null
    private var rowPixelScratch: IntArray? = null

    fun setFpsCap(fpsCap: Int) {
        minFrameIntervalMs = if (fpsCap > 0) (1000L / fpsCap.coerceIn(8, 30)) else 0L
    }

    fun init(engineMode: EngineMode, deviceProfile: DeviceOptimizationProfile): Boolean {
        if (isClosed.get()) return false
        val orderedDelegates = when (engineMode) {
            EngineMode.CPU -> listOf(Delegate.CPU)
            EngineMode.GPU -> listOf(Delegate.GPU, Delegate.CPU)
            EngineMode.AUTO -> if (deviceProfile.useLightweightPipeline) {
                listOf(Delegate.CPU)
            } else {
                listOf(Delegate.GPU, Delegate.CPU)
            }
        }

        var created: Pair<HandLandmarker, String>? = null
        for (delegate in orderedDelegates) {
            created = tryCreate(delegate)
            if (created != null) break
        }
        if (created == null) {
            onError("Could not initialize hand tracking model on this device.")
            return false
        }

        synchronized(landmarkerLock) {
            if (isClosed.get()) {
                try {
                    created.first.close()
                } catch (_: Throwable) {
                }
                return false
            }
            try {
                handLandmarker?.close()
            } catch (_: Throwable) {
            }
            handLandmarker = created.first
            delegateName = created.second
            isProcessing.set(false)
        }

        RuntimeState.setDelegateName(delegateName)
        return true
    }

    private fun tryCreate(delegate: Delegate): Pair<HandLandmarker, String>? {
        return try {
            val baseOptions = BaseOptions.builder()
                .setDelegate(delegate)
                .setModelAssetPath(MODEL_ASSET_PATH)
                .build()

            val options = HandLandmarker.HandLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setMinHandDetectionConfidence(0.55f)
                .setMinHandPresenceConfidence(0.50f)
                .setMinTrackingConfidence(0.50f)
                .setNumHands(1)
                .setRunningMode(RunningMode.LIVE_STREAM)
                .setResultListener(::handleResult)
                .setErrorListener { error ->
                    isProcessing.set(false)
                    Log.w(TAG, "MediaPipe error on $delegateName: ${error.message}")
                    if (!isClosed.get()) {
                        onError(error.message ?: "Hand tracking error")
                    }
                }
                .build()

            val landmarker = HandLandmarker.createFromOptions(context, options)
            Log.i(TAG, "Initialized HandLandmarker with $delegate delegate")
            landmarker to delegate.name
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to init HandLandmarker with $delegate", t)
            null
        }
    }

    fun setFrontCamera(isFront: Boolean) {
        mirrorHorizontally = isFront
    }

    /**
     * Analyzes a CameraX RGBA_8888 ImageProxy frame asynchronously.
     * Always closes [imageProxy] in a finally block.
     */
    fun analyzeFrame(imageProxy: ImageProxy, isFrontCamera: Boolean) {
        try {
            if (isClosed.get()) return
            val nowElapsed = SystemClock.elapsedRealtime()

            // Respect FPS cap before doing any pixel copy work (saves CPU/battery on Go devices)
            val interval = minFrameIntervalMs
            if (interval > 0L && (nowElapsed - lastAcceptedFrameMs) < interval) return

            // Watchdog: reset busy flag if an async driver callback ever got dropped
            if (isProcessing.get() && (nowElapsed - lastDispatchedWallMs) > WATCHDOG_RESET_MS) {
                isProcessing.set(false)
            }
            if (!isProcessing.compareAndSet(false, true)) return

            mirrorHorizontally = isFrontCamera
            val rotationDegrees = imageProxy.imageInfo.rotationDegrees

            val bitmap = copyRgbaToBitmap(imageProxy)
            if (bitmap == null) {
                isProcessing.set(false)
                return
            }

            val nowUptime = SystemClock.uptimeMillis()
            val timestampMs = if (nowUptime <= lastTimestampMs) lastTimestampMs + 1L else nowUptime
            lastTimestampMs = timestampMs
            lastAcceptedFrameMs = nowElapsed
            lastDispatchedWallMs = nowElapsed

            val mpImage = BitmapImageBuilder(bitmap).build()
            val processingOptions = ImageProcessingOptions.builder()
                .setRotationDegrees(rotationDegrees)
                .build()

            val dispatched = synchronized(landmarkerLock) {
                val lm = handLandmarker
                if (lm == null || isClosed.get()) {
                    false
                } else {
                    lm.detectAsync(mpImage, processingOptions, timestampMs)
                    true
                }
            }
            if (!dispatched) {
                isProcessing.set(false)
            }
        } catch (t: Throwable) {
            isProcessing.set(false)
            Log.w(TAG, "Frame analysis skipped: ${t.message}")
        } finally {
            imageProxy.close()
        }
    }

    private fun copyRgbaToBitmap(imageProxy: ImageProxy): Bitmap? {
        val plane = imageProxy.planes.firstOrNull() ?: return null
        val buffer = plane.buffer
        buffer.rewind()
        val width = imageProxy.width
        val height = imageProxy.height
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val rowPadding = rowStride - pixelStride * width

        return if (rowPadding == 0) {
            val target = reusableBitmap?.takeIf { it.width == width && it.height == height }
                ?: Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                    reusableBitmap?.recycle()
                    reusableBitmap = it
                }
            target.copyPixelsFromBuffer(buffer)
            target
        } else {
            val paddedWidth = width + rowPadding / pixelStride
            val src = paddedBitmap?.takeIf { it.width == paddedWidth && it.height == height }
                ?: Bitmap.createBitmap(paddedWidth, height, Bitmap.Config.ARGB_8888).also {
                    paddedBitmap?.recycle()
                    paddedBitmap = it
                }
            src.copyPixelsFromBuffer(buffer)
            val cropped = reusableBitmap?.takeIf { it.width == width && it.height == height }
                ?: Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                    reusableBitmap?.recycle()
                    reusableBitmap = it
                }
            val scratch = rowPixelScratch?.takeIf { it.size == width }
                ?: IntArray(width).also { rowPixelScratch = it }
            for (y in 0 until height) {
                src.getPixels(scratch, 0, width, 0, y, width, 1)
                cropped.setPixels(scratch, 0, width, 0, y, width, 1)
            }
            cropped
        }
    }

    private fun handleResult(result: HandLandmarkerResult, inputImage: MPImage) {
        try {
            if (isClosed.get()) return
            updateFps()

            val hands = result.landmarks()
            if (hands.isEmpty() || hands.first().size < 21) {
                onResult(null, currentFps, delegateName)
                return
            }

            val rawLandmarks = hands.first()
            val mirror = mirrorHorizontally
            val normalizedPoints = rawLandmarks.map { landmark ->
                val x = if (mirror) (1f - landmark.x()) else landmark.x()
                Point2D(x = x.coerceIn(0f, 1f), y = landmark.y().coerceIn(0f, 1f))
            }

            val rawHandedness = result.handedness().firstOrNull()?.firstOrNull()?.categoryName() ?: "Hand"
            val handedness = if (mirror) {
                when (rawHandedness) {
                    "Left" -> "Right"
                    "Right" -> "Left"
                    else -> rawHandedness
                }
            } else {
                rawHandedness
            }

            onResult(
                HandFrame(
                    landmarks = normalizedPoints,
                    handedness = handedness,
                    timestampMs = result.timestampMs()
                ),
                currentFps,
                delegateName
            )
        } finally {
            isProcessing.set(false)
        }
    }

    private fun updateFps() {
        frameCounter++
        val now = SystemClock.elapsedRealtime()
        val elapsed = now - fpsWindowStartMs
        if (elapsed >= 500L) {
            currentFps = ((frameCounter * 1000f) / elapsed).toInt()
            frameCounter = 0
            fpsWindowStartMs = now
        }
    }

    fun close() {
        if (!isClosed.compareAndSet(false, true)) return
        synchronized(landmarkerLock) {
            try {
                handLandmarker?.close()
            } catch (_: Throwable) {
            }
            handLandmarker = null
            reusableBitmap?.recycle()
            reusableBitmap = null
            paddedBitmap?.recycle()
            paddedBitmap = null
            rowPixelScratch = null
        }
    }

    companion object {
        private const val TAG = "AirScrollHandTracker"
        private const val MODEL_ASSET_PATH = "hand_landmarker.task"
        private const val WATCHDOG_RESET_MS = 1500L
    }
}
