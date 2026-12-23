package com.airscroll.app.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.VibrationEffect
import android.os.VibratorManager
import android.util.Log
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.airscroll.app.gesture.GestureAction
import com.airscroll.app.tracking.RuntimeState

/**
 * AccessibilityService that:
 * 1) Injects real touch gestures (swipes, single tap, double tap) into whichever app is on screen.
 * 2) Tracks the active foreground package via TYPE_WINDOW_STATE_CHANGED for the per-app filter.
 */
class AirScrollAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        RuntimeState.setAccessibilityConnected(true)
        Log.i(TAG, "AirScrollAccessibilityService connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg in IGNORED_PACKAGES) return
        RuntimeState.setForegroundPackage(pkg)
    }

    override fun onInterrupt() {
        Log.w(TAG, "AirScrollAccessibilityService interrupted")
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) {
            instance = null
        }
        RuntimeState.setAccessibilityConnected(false)
        Log.i(TAG, "AirScrollAccessibilityService destroyed")
    }

    fun performAction(
        action: GestureAction,
        swipeDurationMs: Long,
        hapticEnabled: Boolean
    ): Boolean {
        val bounds = getSystemService(WindowManager::class.java).currentWindowMetrics.bounds
        val w = bounds.width().toFloat().coerceAtLeast(100f)
        val h = bounds.height().toFloat().coerceAtLeast(100f)
        val duration = swipeDurationMs.coerceIn(120L, 450L)

        val gesture = when (action) {
            GestureAction.SWIPE_UP -> buildSwipe(
                startX = w * 0.50f,
                startY = h * 0.78f,
                endX = w * 0.50f,
                endY = h * 0.20f,
                durationMs = duration
            )

            GestureAction.SWIPE_DOWN -> buildSwipe(
                startX = w * 0.50f,
                startY = h * 0.22f,
                endX = w * 0.50f,
                endY = h * 0.80f,
                durationMs = duration
            )

            GestureAction.SWIPE_LEFT -> buildSwipe(
                startX = w * 0.84f,
                startY = h * 0.50f,
                endX = w * 0.16f,
                endY = h * 0.50f,
                durationMs = duration.coerceAtMost(320L)
            )

            GestureAction.SWIPE_RIGHT -> buildSwipe(
                startX = w * 0.16f,
                startY = h * 0.50f,
                endX = w * 0.84f,
                endY = h * 0.50f,
                durationMs = duration.coerceAtMost(320L)
            )

            GestureAction.PLAY_PAUSE -> buildTap(
                x = w * 0.50f,
                y = h * 0.50f
            )

            GestureAction.LIKE -> buildDoubleTap(
                x = w * 0.50f,
                y = h * 0.48f
            )
        }

        val dispatched = dispatchGesture(gesture, null, null)
        if (dispatched && hapticEnabled) {
            triggerHapticPulse(action)
        }
        return dispatched
    }

    private fun buildSwipe(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        durationMs: Long
    ): GestureDescription {
        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        return GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, durationMs))
            .build()
    }

    private fun buildTap(x: Float, y: Float): GestureDescription {
        val path = Path().apply { moveTo(x, y) }
        return GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 45L))
            .build()
    }

    private fun buildDoubleTap(x: Float, y: Float): GestureDescription {
        val path1 = Path().apply { moveTo(x, y) }
        val path2 = Path().apply { moveTo(x, y) }
        return GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path1, 0L, 40L))
            .addStroke(GestureDescription.StrokeDescription(path2, 130L, 40L))
            .build()
    }

    private fun triggerHapticPulse(action: GestureAction) {
        try {
            val vibratorManager = getSystemService(VibratorManager::class.java) ?: return
            val vibrator = vibratorManager.defaultVibrator
            if (!vibrator.hasVibrator()) return
            val effect = when (action) {
                GestureAction.LIKE -> VibrationEffect.createWaveform(
                    longArrayOf(0L, 28L, 45L, 38L),
                    intArrayOf(0, 180, 0, 220),
                    -1
                )
                GestureAction.PLAY_PAUSE -> VibrationEffect.createOneShot(45L, 170)
                else -> VibrationEffect.createOneShot(28L, 140)
            }
            vibrator.vibrate(effect)
        } catch (_: Throwable) {
        }
    }

    companion object {
        private const val TAG = "AirScrollA11y"

        @Volatile
        var instance: AirScrollAccessibilityService? = null
            private set

        private val IGNORED_PACKAGES = setOf(
            "android",
            "com.android.systemui",
            "com.google.android.inputmethod.latin",
            "com.samsung.android.honeyboard",
            "com.touchtype.swiftkey"
        )
    }
}
