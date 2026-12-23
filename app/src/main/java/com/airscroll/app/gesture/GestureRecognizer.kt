package com.airscroll.app.gesture

import kotlin.math.abs
import kotlin.math.hypot

/**
 * Pure-Kotlin, scale-invariant, handedness-agnostic gesture state machine.
 *
 * Primary gesture:
 * - Form a ring (thumb tip + index tip touching), then drag hand UP/DOWN/LEFT/RIGHT.
 *   As soon as displacement crosses [GestureConfig.swipeDistance], the swipe fires immediately
 *   and latches until the ring is released so a single movement never double-scrolls.
 *
 * Secondary gestures (individually toggleable):
 * - Open palm held briefly -> PLAY_PAUSE (single tap).
 * - Peace / V-sign held briefly -> LIKE (double tap).
 */
class GestureRecognizer(
    private var config: GestureConfig = GestureConfig()
) {
    private var isPinched = false
    private var pinchLatched = false
    private var anchorPoint: Point2D? = null
    private var smoothedRing: Point2D? = null

    private var activeHoldPose: HandPose = HandPose.NONE
    private var holdStartMs: Long = 0L
    private var holdLatched = false

    private var lastHandSeenMs: Long = 0L
    private var lastActionTimeMs: Long = Long.MIN_VALUE / 2
    private var lastAction: GestureAction? = null

    fun updateConfig(newConfig: GestureConfig) {
        config = newConfig
    }

    fun reset() {
        isPinched = false
        pinchLatched = false
        anchorPoint = null
        smoothedRing = null
        activeHoldPose = HandPose.NONE
        holdStartMs = 0L
        holdLatched = false
        lastHandSeenMs = 0L
    }

    fun processNoHand(timestampMs: Long): RecognitionOutput {
        if (lastHandSeenMs > 0L && timestampMs - lastHandSeenMs > HAND_LOSS_RESET_MS) {
            reset()
        }
        val inCooldown = isInCooldown(timestampMs)
        return RecognitionOutput(
            action = null,
            state = GestureDebugState(
                isHandDetected = false,
                inCooldown = inCooldown,
                lastAction = lastAction,
                lastActionTimeMs = if (lastAction != null) lastActionTimeMs else 0L
            )
        )
    }

    fun processFrame(frame: HandFrame): RecognitionOutput {
        val lm = frame.landmarks
        if (lm.size < 21) {
            return processNoHand(frame.timestampMs)
        }

        val ts = frame.timestampMs
        if (lastHandSeenMs > 0L && ts - lastHandSeenMs > HAND_LOSS_RESET_MS) {
            reset()
        }
        lastHandSeenMs = ts

        val wrist = lm[HandLandmarkIndex.WRIST]
        val middleMcp = lm[HandLandmarkIndex.MIDDLE_MCP]
        val handScale = distance(wrist, middleMcp)
        if (handScale < MIN_HAND_SCALE) {
            return processNoHand(ts)
        }

        val thumbTip = lm[HandLandmarkIndex.THUMB_TIP]
        val indexTip = lm[HandLandmarkIndex.INDEX_TIP]
        val normalizedPinch = distance(thumbTip, indexTip) / handScale

        val pinchEnter = config.pinchThreshold
        val pinchExit = pinchEnter + PINCH_HYSTERESIS

        val rawRing = Point2D(
            x = (thumbTip.x + indexTip.x) * 0.5f,
            y = (thumbTip.y + indexTip.y) * 0.5f
        )

        val wasPinched = isPinched
        isPinched = if (wasPinched) {
            normalizedPinch <= pinchExit
        } else {
            normalizedPinch <= pinchEnter
        }

        var triggeredAction: GestureAction? = null
        var swipeProgress = 0f
        var dominantAxis = ""
        var holdProgress = 0f
        var currentPose = HandPose.NONE
        val inCooldown = isInCooldown(ts)

        if (isPinched) {
            // Leaving any pose hold immediately when a ring is formed
            resetHoldPose()
            currentPose = HandPose.PINCH_RING

            val prevSmooth = smoothedRing
            val nextSmooth = if (!wasPinched || prevSmooth == null) {
                rawRing
            } else {
                Point2D(
                    x = prevSmooth.x + (rawRing.x - prevSmooth.x) * RING_SMOOTHING_ALPHA,
                    y = prevSmooth.y + (rawRing.y - prevSmooth.y) * RING_SMOOTHING_ALPHA
                )
            }
            smoothedRing = nextSmooth

            if (!wasPinched || anchorPoint == null) {
                anchorPoint = nextSmooth
                pinchLatched = false
            }

            val anchor = anchorPoint!!
            val dx = nextSmooth.x - anchor.x
            val dy = nextSmooth.y - anchor.y
            val absDx = abs(dx)
            val absDy = abs(dy)
            val dist = hypot(dx, dy)
            val threshold = config.swipeDistance.coerceAtLeast(0.03f)
            swipeProgress = (dist / threshold).coerceIn(0f, 1.25f)

            if (absDy >= absDx) {
                dominantAxis = if (dy < 0f) "UP" else "DOWN"
            } else {
                dominantAxis = if (dx < 0f) "LEFT" else "RIGHT"
            }

            if (!pinchLatched && !inCooldown) {
                val candidate = resolveSwipeCandidate(dx, dy, absDx, absDy, threshold)
                if (candidate != null) {
                    triggeredAction = candidate
                    pinchLatched = true
                    markTriggered(candidate, ts)
                }
            }
        } else {
            // Ring opened — clear pinch latch so next ring starts fresh
            pinchLatched = false
            anchorPoint = null
            smoothedRing = null

            val detectedPose = classifySecondaryPose(lm, handScale)
            currentPose = detectedPose

            if (detectedPose == HandPose.OPEN_PALM && config.playPauseEnabled) {
                val result = updateHoldPose(HandPose.OPEN_PALM, ts, config.palmHoldMs, inCooldown)
                holdProgress = result.progress
                if (result.fired) {
                    triggeredAction = GestureAction.PLAY_PAUSE
                    markTriggered(triggeredAction, ts)
                }
            } else if (detectedPose == HandPose.PEACE_SIGN && config.likeEnabled) {
                val result = updateHoldPose(HandPose.PEACE_SIGN, ts, config.peaceHoldMs, inCooldown)
                holdProgress = result.progress
                if (result.fired) {
                    triggeredAction = GestureAction.LIKE
                    markTriggered(triggeredAction, ts)
                }
            } else {
                resetHoldPose()
            }
        }

        val state = GestureDebugState(
            landmarks = lm,
            handedness = frame.handedness,
            isHandDetected = true,
            isPinched = isPinched,
            isPinchLatched = pinchLatched,
            normalizedPinch = normalizedPinch,
            ringPoint = smoothedRing ?: rawRing,
            anchorPoint = anchorPoint,
            swipeProgress = swipeProgress,
            dominantAxis = dominantAxis,
            pose = currentPose,
            holdProgress = holdProgress,
            inCooldown = isInCooldown(ts),
            lastAction = lastAction,
            lastActionTimeMs = if (lastAction != null) lastActionTimeMs else 0L
        )

        return RecognitionOutput(action = triggeredAction, state = state)
    }

    private fun resolveSwipeCandidate(
        dx: Float,
        dy: Float,
        absDx: Float,
        absDy: Float,
        threshold: Float
    ): GestureAction? {
        if (absDy >= threshold && absDy >= absDx * AXIS_DOMINANCE_RATIO) {
            return when {
                dy < 0f -> GestureAction.SWIPE_UP
                dy > 0f && config.swipeDownEnabled -> GestureAction.SWIPE_DOWN
                else -> null
            }
        }
        if (config.swipeHorizontalEnabled && absDx >= threshold && absDx >= absDy * AXIS_DOMINANCE_RATIO) {
            return if (dx < 0f) GestureAction.SWIPE_LEFT else GestureAction.SWIPE_RIGHT
        }
        return null
    }

    private fun classifySecondaryPose(lm: List<Point2D>, handScale: Float): HandPose {
        val wrist = lm[HandLandmarkIndex.WRIST]
        val indexExtended = isFingerExtended(
            wrist,
            lm[HandLandmarkIndex.INDEX_MCP],
            lm[HandLandmarkIndex.INDEX_PIP],
            lm[HandLandmarkIndex.INDEX_TIP]
        )
        val middleExtended = isFingerExtended(
            wrist,
            lm[HandLandmarkIndex.MIDDLE_MCP],
            lm[HandLandmarkIndex.MIDDLE_PIP],
            lm[HandLandmarkIndex.MIDDLE_TIP]
        )
        val ringExtended = isFingerExtended(
            wrist,
            lm[HandLandmarkIndex.RING_MCP],
            lm[HandLandmarkIndex.RING_PIP],
            lm[HandLandmarkIndex.RING_TIP]
        )
        val pinkyExtended = isFingerExtended(
            wrist,
            lm[HandLandmarkIndex.PINKY_MCP],
            lm[HandLandmarkIndex.PINKY_PIP],
            lm[HandLandmarkIndex.PINKY_TIP]
        )
        val ringCurled = isFingerCurled(
            wrist,
            lm[HandLandmarkIndex.RING_PIP],
            lm[HandLandmarkIndex.RING_TIP]
        )
        val pinkyCurled = isFingerCurled(
            wrist,
            lm[HandLandmarkIndex.PINKY_PIP],
            lm[HandLandmarkIndex.PINKY_TIP]
        )

        val thumbTip = lm[HandLandmarkIndex.THUMB_TIP]
        val pinkyMcp = lm[HandLandmarkIndex.PINKY_MCP]
        val indexMcp = lm[HandLandmarkIndex.INDEX_MCP]
        val thumbExtended = distance(pinkyMcp, thumbTip) > handScale * 1.0f &&
            distance(indexMcp, thumbTip) > handScale * 0.55f

        val vSpread = distance(
            lm[HandLandmarkIndex.INDEX_TIP],
            lm[HandLandmarkIndex.MIDDLE_TIP]
        ) / handScale

        return when {
            indexExtended && middleExtended && ringCurled && pinkyCurled && vSpread >= 0.28f -> {
                HandPose.PEACE_SIGN
            }
            indexExtended && middleExtended && ringExtended && pinkyExtended && thumbExtended -> {
                HandPose.OPEN_PALM
            }
            else -> HandPose.NONE
        }
    }

    private fun isFingerExtended(wrist: Point2D, mcp: Point2D, pip: Point2D, tip: Point2D): Boolean {
        val dTip = distance(wrist, tip)
        val dPip = distance(wrist, pip)
        val dMcp = distance(wrist, mcp)
        return dTip > dPip * 1.15f && dTip > dMcp * 1.35f
    }

    private fun isFingerCurled(wrist: Point2D, pip: Point2D, tip: Point2D): Boolean {
        return distance(wrist, tip) < distance(wrist, pip) * 1.12f
    }

    private data class HoldResult(val progress: Float, val fired: Boolean)

    private fun updateHoldPose(
        pose: HandPose,
        timestampMs: Long,
        requiredHoldMs: Long,
        inCooldown: Boolean
    ): HoldResult {
        if (activeHoldPose != pose) {
            activeHoldPose = pose
            holdStartMs = timestampMs
            holdLatched = false
            return HoldResult(progress = 0f, fired = false)
        }
        if (holdLatched) {
            return HoldResult(progress = 1f, fired = false)
        }
        val elapsed = (timestampMs - holdStartMs).coerceAtLeast(0L)
        val progress = (elapsed.toFloat() / requiredHoldMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
        return if (elapsed >= requiredHoldMs && !inCooldown) {
            holdLatched = true
            HoldResult(progress = 1f, fired = true)
        } else {
            HoldResult(progress = progress, fired = false)
        }
    }

    private fun resetHoldPose() {
        activeHoldPose = HandPose.NONE
        holdStartMs = 0L
        holdLatched = false
    }

    private fun isInCooldown(timestampMs: Long): Boolean {
        return (timestampMs - lastActionTimeMs) < config.cooldownMs
    }

    private fun markTriggered(action: GestureAction, timestampMs: Long) {
        lastAction = action
        lastActionTimeMs = timestampMs
    }

    private fun distance(a: Point2D, b: Point2D): Float = hypot(a.x - b.x, a.y - b.y)

    companion object {
        const val MIN_HAND_SCALE = 0.03f
        const val PINCH_HYSTERESIS = 0.14f
        const val RING_SMOOTHING_ALPHA = 0.55f
        const val AXIS_DOMINANCE_RATIO = 1.25f
        const val HAND_LOSS_RESET_MS = 280L
    }
}
