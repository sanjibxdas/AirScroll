package com.airscroll.app.tracking

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import androidx.camera.core.ImageProxy
import com.airscroll.app.gesture.HandFrame
import com.airscroll.app.gesture.Point2D
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.ImageProcessingOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Wraps MediaPipe HandLandmarker in LIVE_STREAM mode for up to 30 FPS on-device hand tracking.
 * Automatically falls back from GPU delegate to CPU delegate if a device driver rejects GPU init.
 */
class HandTracker(
    private val context: Context,
    private val onResult: (handFrame: HandFrame?, fps: Int, delegateName: String) -> Unit,
    private val onError: (String) -> Unit
) {
    private var handLandmarker: HandLandmarker? = null
    private var delegateName: String = "CPU"
    private val isProcessing = AtomicBoolean(false)
    private val isClosed = AtomicBoolean(false)

    @Volatile
    private var mirrorHorizontally: Boolean = true
    private var lastTimestampMs: Long = 0L

    private var frameCounter = 0
    private var fpsWindowStartMs = SystemClock.elapsedRealtime()
    private var currentFps = 0

    private var reusableBitmap: Bitmap? = null
    private var paddedBitmap: Bitmap? = null

    fun init(): Boolean {
        if (isClosed.get()) return false
        val created = tryCreate(Delegate.GPU) ?: tryCreate(Delegate.CPU)
        if (created == null) {
            onError("Could not initialize hand tracking model on this device.")
            return false
        }
        handLandmarker = created.first
        delegateName = created.second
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
            val landmarker = handLandmarker ?: return
            if (isClosed.get()) return
            // Drop incoming frame if MediaPipe is still finishing the previous one (lowest latency)
            if (!isProcessing.compareAndSet(false, true)) return

            mirrorHorizontally = isFrontCamera
            val rotationDegrees = imageProxy.imageInfo.rotationDegrees

            val bitmap = copyRgbaToBitmap(imageProxy)
            if (bitmap == null) {
                isProcessing.set(false)
                return
            }

            val now = SystemClock.uptimeMillis()
            val timestampMs = if (now <= lastTimestampMs) lastTimestampMs + 1L else now
            lastTimestampMs = timestampMs

            val mpImage = BitmapImageBuilder(bitmap).build()
            val processingOptions = ImageProcessingOptions.builder()
                .setRotationDegrees(rotationDegrees)
                .build()

            landmarker.detectAsync(mpImage, processingOptions, timestampMs)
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
            // Crop away row padding into reusableBitmap
            val cropped = reusableBitmap?.takeIf { it.width == width && it.height == height }
                ?: Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                    reusableBitmap?.recycle()
                    reusableBitmap = it
                }
            val pixels = IntArray(width)
            for (y in 0 until height) {
                src.getPixels(pixels, 0, width, 0, y, width, 1)
                cropped.setPixels(pixels, 0, width, 0, y, width, 1)
            }
            cropped
        }
    }

    private fun handleResult(result: HandLandmarkerResult, inputImage: com.google.mediapipe.framework.image.MPImage) {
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
            // Note: MediaPipe handedness assumes mirrored selfie space differently; preserve clean label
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
        try {
            handLandmarker?.close()
        } catch (_: Throwable) {
        }
        handLandmarker = null
        reusableBitmap?.recycle()
        reusableBitmap = null
        paddedBitmap?.recycle()
        paddedBitmap = null
    }

    companion object {
        private const val TAG = "AirScrollHandTracker"
        private const val MODEL_ASSET_PATH = "hand_landmarker.task"
    }
}
