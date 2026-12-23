package com.airscroll.app.gesture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureRecognizerTest {

    private fun buildHand(
        originX: Float = 0.5f,
        originY: Float = 0.65f,
        pinchGap: Float = 0.08f,
        handedness: String = "Right",
        indexExtended: Boolean = false,
        middleExtended: Boolean = false,
        ringExtended: Boolean = false,
        pinkyExtended: Boolean = false,
        thumbExtended: Boolean = false,
        alignedSpread: Boolean = true,
        bentFingers: Boolean = false,
        upsideDown: Boolean = false
    ): List<Point2D> {
        val pts = MutableList(21) { Point2D(originX, originY) }
        val xSign = if (handedness == "Right") 1f else -1f
        val yDir = if (upsideDown) 1f else -1f

        pts[0] = Point2D(originX, originY)
        pts[1] = Point2D(originX - 0.03f * xSign, originY + 0.03f * yDir)
        pts[2] = Point2D(originX - 0.06f * xSign, originY + 0.06f * yDir)
        pts[3] = Point2D(originX - 0.07f * xSign, originY + 0.10f * yDir)
        pts[5] = Point2D(originX - 0.04f * xSign, originY + 0.11f * yDir)
        pts[9] = Point2D(originX, originY + 0.12f * yDir)
        pts[13] = Point2D(originX + 0.04f * xSign, originY + 0.11f * yDir)
        pts[17] = Point2D(originX + 0.07f * xSign, originY + 0.09f * yDir)

        pts[4] = if (thumbExtended) {
            Point2D(originX - 0.14f * xSign, originY + 0.10f * yDir)
        } else {
            Point2D(originX - 0.03f * xSign - pinchGap * 0.5f, originY + 0.16f * yDir)
        }

        fun setFinger(mcpIdx: Int, pipIdx: Int, dipIdx: Int, tipIdx: Int, spreadX: Float, ext: Boolean) {
            val mcp = pts[mcpIdx]
            if (ext) {
                val bend = if (bentFingers) 0.06f * xSign else 0f
                pts[pipIdx] = Point2D(mcp.x + spreadX * 0.3f, mcp.y + 0.07f * yDir)
                pts[dipIdx] = Point2D(mcp.x + spreadX * 0.6f + bend * 0.5f, mcp.y + 0.12f * yDir)
                pts[tipIdx] = Point2D(mcp.x + spreadX + bend, mcp.y + 0.17f * yDir)
            } else {
                pts[pipIdx] = Point2D(mcp.x, mcp.y + 0.05f * yDir)
                pts[dipIdx] = Point2D(mcp.x, mcp.y + 0.02f * yDir)
                pts[tipIdx] = Point2D(mcp.x, mcp.y - 0.01f * yDir)
            }
        }

        val spreadScale = if (alignedSpread) 0.25f else 1.8f
        if (indexExtended) {
            setFinger(5, 6, 7, 8, spreadX = -0.04f * xSign * spreadScale, ext = true)
        } else {
            pts[6] = Point2D(pts[5].x, originY + 0.15f * yDir)
            pts[7] = Point2D(pts[5].x, originY + 0.16f * yDir)
            pts[8] = Point2D(pts[4].x + pinchGap, originY + 0.16f * yDir)
        }
        setFinger(9, 10, 11, 12, spreadX = 0.005f * xSign * spreadScale, ext = middleExtended)
        setFinger(13, 14, 15, 16, spreadX = 0.025f * xSign * spreadScale, ext = ringExtended)
        setFinger(17, 18, 19, 20, spreadX = 0.045f * xSign * spreadScale, ext = pinkyExtended)

        return pts
    }

    @Test
    fun ringSwipeUp_firesImmediatelyForRightAndLeftHand() {
        for (hand in listOf("Right", "Left")) {
            val recognizer = GestureRecognizer(GestureConfig(swipeDistance = 0.075f, cooldownMs = 420L))
            val start = recognizer.processFrame(HandFrame(buildHand(originY = 0.65f, pinchGap = 0.01f, handedness = hand), hand, 100L))
            assertNull("Should not fire on initial pinch for $hand", start.action)
            assertTrue("Should detect pinch ring for $hand", start.state.isPinched)

            val move = recognizer.processFrame(HandFrame(buildHand(originY = 0.50f, pinchGap = 0.01f, handedness = hand), hand, 140L))
            assertEquals("Expected SWIPE_UP for $hand", GestureAction.SWIPE_UP, move.action)
            assertTrue("Should latch after firing", move.state.isPinchLatched)

            val backDown = recognizer.processFrame(HandFrame(buildHand(originY = 0.72f, pinchGap = 0.01f, handedness = hand), hand, 900L))
            assertNull(backDown.action)
        }
    }

    @Test
    fun ringRelease_resetsLatchForNextSwipe() {
        val recognizer = GestureRecognizer(GestureConfig(swipeDistance = 0.075f, cooldownMs = 300L))
        recognizer.processFrame(HandFrame(buildHand(originY = 0.65f, pinchGap = 0.01f), "Right", 100L))
        val first = recognizer.processFrame(HandFrame(buildHand(originY = 0.50f, pinchGap = 0.01f), "Right", 130L))
        assertEquals(GestureAction.SWIPE_UP, first.action)

        val open = recognizer.processFrame(HandFrame(buildHand(originY = 0.65f, pinchGap = 0.14f), "Right", 300L))
        assertFalse(open.state.isPinched)

        recognizer.processFrame(HandFrame(buildHand(originY = 0.45f, pinchGap = 0.01f), "Right", 460L))
        val second = recognizer.processFrame(HandFrame(buildHand(originY = 0.65f, pinchGap = 0.01f), "Right", 500L))
        assertEquals(GestureAction.SWIPE_DOWN, second.action)
    }

    @Test
    fun horizontalSwipes_fireAndRespectToggle() {
        val enabled = GestureRecognizer(GestureConfig(swipeDistance = 0.075f, swipeHorizontalEnabled = true))
        enabled.processFrame(HandFrame(buildHand(originX = 0.60f, pinchGap = 0.01f), "Right", 100L))
        assertEquals(
            GestureAction.SWIPE_LEFT,
            enabled.processFrame(HandFrame(buildHand(originX = 0.45f, pinchGap = 0.01f), "Right", 140L)).action
        )

        val disabled = GestureRecognizer(GestureConfig(swipeDistance = 0.075f, swipeHorizontalEnabled = false))
        disabled.processFrame(HandFrame(buildHand(originX = 0.60f, pinchGap = 0.01f), "Right", 100L))
        assertNull(disabled.processFrame(HandFrame(buildHand(originX = 0.45f, pinchGap = 0.01f), "Right", 140L)).action)
    }

    @Test
    fun uprightAlignedOpenPalm_triggersPlayPauseOnlyAfterHold() {
        val recognizer = GestureRecognizer(GestureConfig(palmHoldMs = 700L, cooldownMs = 300L))
        val palm = buildHand(
            originY = 0.65f,
            pinchGap = 0.15f,
            indexExtended = true,
            middleExtended = true,
            ringExtended = true,
            pinkyExtended = true,
            thumbExtended = true,
            alignedSpread = true
        )

        var t = 100L
        while (t < 800L) {
            val out = recognizer.processFrame(HandFrame(palm, "Right", t))
            assertEquals(HandPose.OPEN_PALM, out.state.pose)
            assertNull("Should not trigger before hold finishes at t=$t", out.action)
            t += 50L
        }
        val fired = recognizer.processFrame(HandFrame(palm, "Right", 800L))
        assertEquals(GestureAction.PLAY_PAUSE, fired.action)
        assertNull(recognizer.processFrame(HandFrame(palm, "Right", 850L)).action)
    }

    @Test
    fun upsideDownOrRelaxedOrLowPalm_neverTriggersPlayPause() {
        val recognizer = GestureRecognizer(GestureConfig(palmHoldMs = 300L, cooldownMs = 200L))

        val cases = listOf(
            "upsideDown" to buildHand(
                originY = 0.45f, pinchGap = 0.15f,
                indexExtended = true, middleExtended = true, ringExtended = true, pinkyExtended = true,
                thumbExtended = true, upsideDown = true
            ),
            "bentRelaxed" to buildHand(
                originY = 0.65f, pinchGap = 0.15f,
                indexExtended = true, middleExtended = true, ringExtended = true, pinkyExtended = true,
                thumbExtended = true, bentFingers = true
            ),
            "restingAtBottom" to buildHand(
                originY = 0.93f, pinchGap = 0.15f,
                indexExtended = true, middleExtended = true, ringExtended = true, pinkyExtended = true,
                thumbExtended = true
            ),
            "splayedUnaligned" to buildHand(
                originY = 0.65f, pinchGap = 0.15f,
                indexExtended = true, middleExtended = true, ringExtended = true, pinkyExtended = true,
                thumbExtended = true, alignedSpread = false
            )
        )

        for ((name, hand) in cases) {
            recognizer.reset()
            var t = 100L
            while (t <= 900L) {
                val out = recognizer.processFrame(HandFrame(hand, "Right", t))
                assertNull("$name must not trigger PLAY_PAUSE at t=$t", out.action)
                t += 50L
            }
        }
    }

    @Test
    fun postSwipeGrace_ignoresOpenPalmImmediatelyAfterScrolling() {
        val recognizer = GestureRecognizer(GestureConfig(swipeDistance = 0.075f, palmHoldMs = 300L, postSwipePoseGraceMs = 1200L))
        recognizer.processFrame(HandFrame(buildHand(originY = 0.65f, pinchGap = 0.01f), "Right", 100L))
        assertEquals(
            GestureAction.SWIPE_UP,
            recognizer.processFrame(HandFrame(buildHand(originY = 0.50f, pinchGap = 0.01f), "Right", 140L)).action
        )

        val palm = buildHand(
            originY = 0.65f, pinchGap = 0.15f,
            indexExtended = true, middleExtended = true, ringExtended = true, pinkyExtended = true,
            thumbExtended = true
        )
        // Open palm held during grace period (140..1300ms) must be ignored
        var t = 200L
        while (t <= 1250L) {
            val out = recognizer.processFrame(HandFrame(palm, "Right", t))
            assertEquals(HandPose.NONE, out.state.pose)
            assertNull(out.action)
            t += 50L
        }
    }

    @Test
    fun peaceSignHold_triggersLikeDoubleTap() {
        val recognizer = GestureRecognizer(GestureConfig(peaceHoldMs = 500L, cooldownMs = 300L))
        val peace = buildHand(
            originY = 0.65f,
            pinchGap = 0.15f,
            indexExtended = true,
            middleExtended = true,
            ringExtended = false,
            pinkyExtended = false,
            thumbExtended = false,
            alignedSpread = false // V-spread!
        )

        var t = 100L
        while (t < 600L) {
            val out = recognizer.processFrame(HandFrame(peace, "Left", t))
            assertEquals(HandPose.PEACE_SIGN, out.state.pose)
            assertNull("Should not trigger before hold finishes at t=$t", out.action)
            t += 50L
        }
        val fired = recognizer.processFrame(HandFrame(peace, "Left", 600L))
        assertEquals(GestureAction.LIKE, fired.action)
    }

    @Test
    fun cooldown_suppressesBackToBackTriggers() {
        val recognizer = GestureRecognizer(GestureConfig(swipeDistance = 0.075f, cooldownMs = 1000L))
        recognizer.processFrame(HandFrame(buildHand(originY = 0.65f, pinchGap = 0.01f), "Right", 100L))
        assertEquals(
            GestureAction.SWIPE_UP,
            recognizer.processFrame(HandFrame(buildHand(originY = 0.50f, pinchGap = 0.01f), "Right", 140L)).action
        )
        recognizer.processFrame(HandFrame(buildHand(originY = 0.65f, pinchGap = 0.14f), "Right", 300L))
        recognizer.processFrame(HandFrame(buildHand(originY = 0.65f, pinchGap = 0.01f), "Right", 400L))
        assertNull(recognizer.processFrame(HandFrame(buildHand(originY = 0.50f, pinchGap = 0.01f), "Right", 450L)).action)
    }

    @Test
    fun handLoss_resetsPinchState() {
        val recognizer = GestureRecognizer(GestureConfig(swipeDistance = 0.075f))
        val start = recognizer.processFrame(HandFrame(buildHand(originY = 0.65f, pinchGap = 0.01f), "Right", 100L))
        assertTrue(start.state.isPinched)

        val lost = recognizer.processNoHand(450L)
        assertFalse(lost.state.isHandDetected)

        val reappeared = recognizer.processFrame(HandFrame(buildHand(originY = 0.50f, pinchGap = 0.01f), "Right", 500L))
        assertNull(reappeared.action)
    }
}
