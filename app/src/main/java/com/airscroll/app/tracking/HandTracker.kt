package com.airscroll.app.tracking

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.os.SystemClock
import android.util.Log
import androidx.camera.core.ImageProxy
import com.airscroll.app.gesture.HandFrame
import com.airscroll.app.gesture.Point2D
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Wraps MediaPipe HandLandmarker in LIVE_STREAM mode using the official Google sample
 * pre-rotation pipeline:
 * 1) Rotate & front-mirror the raw camera frame into a compact upright portrait Bitmap
 *    matching PreviewView 1:1 (e.g. 192x256 on Android Go / Unisoc, 240x320 on standard).
 * 2) Pass that upright Bitmap directly to detectAsync() with NO ImageProcessingOptions so
 *    returned normalized landmarks [0..1] align pixel-for-pixel with the camera preview.
 * 3) Tune presence/tracking thresholds so MediaPipe stays in fast single-network tracking mode.
 */
class HandTracker(
    private val context: Context,
    private val onResult: (handFrame: HandFrame?, fps: Int, delegateName: String, frameAspectRatio: Float) -> Unit,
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

    @Volatile
    private var maxInferenceLongSide: Int = 256

    @Volatile
    private var lastFrameAspectRatio: Float = 3f / 4f

    private var lastDispatchedWallMs: Long = 0L
    private var lastAcceptedFrameMs: Long = 0L
    private var lastTimestampMs: Long = 0L

    private var frameCounter = 0
    private var fpsWindowStartMs = SystemClock.elapsedRealtime()
    private var currentFps = 0

    // Pre-allocated buffers for zero steady-state GC pauses on 3GB Go Edition phones
    private var rawBitmap: Bitmap? = null
    private var paddedBitmap: Bitmap? = null
    private var rowPixelScratch: IntArray? = null
    private var uprightBitmap: Bitmap? = null
    private var uprightCanvas: Canvas? = null
    private val transformMatrix = Matrix()
    private val blitPaint = Paint().apply { isFilterBitmap = true }

    fun setFpsCap(fpsCap: Int) {
        minFrameIntervalMs = if (fpsCap > 0) (1000L / fpsCap.coerceIn(8, 30)) else 0L
    }

    fun init(engineMode: EngineMode, deviceProfile: DeviceOptimizationProfile): Boolean {
        if (isClosed.get()) return false
        maxInferenceLongSide = deviceProfile.inferenceMaxLongSide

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

            // Slightly lower presence/tracking thresholds keep MediaPipe in fast crop-only tracking
            // instead of repeatedly re-running the heavy full-frame palm detector (big FPS boost).
            val options = HandLandmarker.HandLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setMinHandDetectionConfidence(0.50f)
                .setMinHandPresenceConfidence(0.32f)
                .setMinTrackingConfidence(0.30f)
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
     * Pre-rotates and front-mirrors directly into a compact upright Bitmap so MediaPipe
     * returns pixel-aligned normalized coordinates without ImageProcessingOptions rotation bugs.
     */
    fun analyzeFrame(imageProxy: ImageProxy, isFrontCamera: Boolean) {
        try {
            if (isClosed.get()) return
            val nowElapsed = SystemClock.elapsedRealtime()

            val interval = minFrameIntervalMs
            if (interval > 0L && (nowElapsed - lastAcceptedFrameMs) < interval) return

            if (isProcessing.get() && (nowElapsed - lastDispatchedWallMs) > WATCHDOG_RESET_MS) {
                isProcessing.set(false)
            }
            if (!isProcessing.compareAndSet(false, true)) return

            mirrorHorizontally = isFrontCamera
            val rotationDegrees = imageProxy.imageInfo.rotationDegrees

            val src = copyRgbaToBitmap(imageProxy)
            if (src == null) {
                isProcessing.set(false)
                return
            }

            val dst = renderUprightFrame(src, rotationDegrees, isFrontCamera)
            lastFrameAspectRatio = dst.width.toFloat() / dst.height.toFloat().coerceAtLeast(1f)

            val nowUptime = SystemClock.uptimeMillis()
            val timestampMs = if (nowUptime <= lastTimestampMs) lastTimestampMs + 1L else nowUptime
            lastTimestampMs = timestampMs
            lastAcceptedFrameMs = nowElapsed
            lastDispatchedWallMs = nowElapsed

            val mpImage = BitmapImageBuilder(dst).build()

            val dispatched = synchronized(landmarkerLock) {
                val lm = handLandmarker
                if (lm == null || isClosed.get()) {
                    false
                } else {
                    // No ImageProcessingOptions needed: dst is already upright & mirrored
                    lm.detectAsync(mpImage, timestampMs)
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

    private fun renderUprightFrame(
        src: Bitmap,
        rotationDegrees: Int,
        mirrorFrontCamera: Boolean
    ): Bitmap {
        val dims = FrameTransform.uprightDimensions(
            srcWidth = src.width,
            srcHeight = src.height,
            rotationDegrees = rotationDegrees,
            maxLongSide = maxInferenceLongSide
        )
        val normRot = ((rotationDegrees % 360) + 360) % 360
        val swapped = normRot == 90 || normRot == 270
        val rotW = if (swapped) src.height else src.width
        val rotH = if (swapped) src.width else src.height
        val scaleX = dims.width.toFloat() / rotW.toFloat()
        val scaleY = dims.height.toFloat() / rotH.toFloat()

        val dst = uprightBitmap?.takeIf { it.width == dims.width && it.height == dims.height }
            ?: Bitmap.createBitmap(dims.width, dims.height, Bitmap.Config.ARGB_8888).also {
                uprightBitmap?.recycle()
                uprightBitmap = it
                uprightCanvas = Canvas(it)
            }
        val canvas = uprightCanvas ?: Canvas(dst).also { uprightCanvas = it }

        transformMatrix.reset()
        transformMatrix.postTranslate(-src.width * 0.5f, -src.height * 0.5f)
        if (normRot != 0) {
            transformMatrix.postRotate(normRot.toFloat())
        }
        transformMatrix.postScale(
            if (mirrorFrontCamera) -scaleX else scaleX,
            scaleY
        )
        transformMatrix.postTranslate(dims.width * 0.5f, dims.height * 0.5f)

        canvas.drawBitmap(src, transformMatrix, blitPaint)
        return dst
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
            val target = rawBitmap?.takeIf { it.width == width && it.height == height }
                ?: Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                    rawBitmap?.recycle()
                    rawBitmap = it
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
            val cropped = rawBitmap?.takeIf { it.width == width && it.height == height }
                ?: Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                    rawBitmap?.recycle()
                    rawBitmap = it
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

            val aspect = lastFrameAspectRatio
            val hands = result.landmarks()
            if (hands.isEmpty() || hands.first().size < 21) {
                onResult(null, currentFps, delegateName, aspect)
                return
            }

            // Landmarks are already in exact upright, selfie-mirrored display coordinates!
            val normalizedPoints = hands.first().map { landmark ->
                Point2D(
                    x = landmark.x().coerceIn(0f, 1f),
                    y = landmark.y().coerceIn(0f, 1f)
                )
            }

            val rawHandedness = result.handedness().firstOrNull()?.firstOrNull()?.categoryName() ?: "Hand"
            // On a selfie-mirrored upright bitmap, MediaPipe reports mirrored handedness labels
            val handedness = if (mirrorHorizontally) {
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
                delegateName,
                aspect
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
            rawBitmap?.recycle()
            rawBitmap = null
            paddedBitmap?.recycle()
            paddedBitmap = null
            uprightBitmap?.recycle()
            uprightBitmap = null
            uprightCanvas = null
            rowPixelScratch = null
        }
    }

    companion object {
        private const val TAG = "AirScrollHandTracker"
        private const val MODEL_ASSET_PATH = "hand_landmarker.task"
        private const val WATCHDOG_RESET_MS = 1500L
    }
}
