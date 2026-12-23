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
        thumbExtended: Boolean = false
    ): List<Point2D> {
        val pts = MutableList(21) { Point2D(originX, originY) }

        // Wrist (0) and MCP knuckles (5, 9, 13, 17) — handScale = 0.12f
        val xSign = if (handedness == "Right") 1f else -1f
        pts[0] = Point2D(originX, originY)
        pts[1] = Point2D(originX - 0.03f * xSign, originY - 0.03f)
        pts[2] = Point2D(originX - 0.06f * xSign, originY - 0.06f)
        pts[3] = Point2D(originX - 0.07f * xSign, originY - 0.10f)
        pts[5] = Point2D(originX - 0.04f * xSign, originY - 0.11f)
        pts[9] = Point2D(originX, originY - 0.12f)
        pts[13] = Point2D(originX + 0.04f * xSign, originY - 0.11f)
        pts[17] = Point2D(originX + 0.07f * xSign, originY - 0.09f)

        // Thumb tip (4)
        pts[4] = if (thumbExtended) {
            Point2D(originX - 0.14f * xSign, originY - 0.10f)
        } else {
            Point2D(originX - 0.03f * xSign - pinchGap * 0.5f, originY - 0.16f)
        }

        fun setFinger(mcpIdx: Int, pipIdx: Int, dipIdx: Int, tipIdx: Int, spreadX: Float, ext: Boolean) {
            val mcp = pts[mcpIdx]
            if (ext) {
                pts[pipIdx] = Point2D(mcp.x + spreadX * 0.3f, mcp.y - 0.07f)
                pts[dipIdx] = Point2D(mcp.x + spreadX * 0.6f, mcp.y - 0.12f)
                pts[tipIdx] = Point2D(mcp.x + spreadX, mcp.y - 0.17f)
            } else {
                pts[pipIdx] = Point2D(mcp.x, mcp.y - 0.05f)
                pts[dipIdx] = Point2D(mcp.x, mcp.y - 0.02f)
                pts[tipIdx] = Point2D(mcp.x, mcp.y + 0.01f)
            }
        }

        if (indexExtended) {
            setFinger(5, 6, 7, 8, spreadX = -0.04f * xSign, ext = true)
        } else {
            pts[6] = Point2D(pts[5].x, originY - 0.15f)
            pts[7] = Point2D(pts[5].x, originY - 0.16f)
            pts[8] = Point2D(pts[4].x + pinchGap, originY - 0.16f)
        }
        setFinger(9, 10, 11, 12, spreadX = 0.01f * xSign, ext = middleExtended)
        setFinger(13, 14, 15, 16, spreadX = 0.03f * xSign, ext = ringExtended)
        setFinger(17, 18, 19, 20, spreadX = 0.05f * xSign, ext = pinkyExtended)

        return pts
    }

    @Test
    fun ringSwipeUp_firesImmediatelyForRightAndLeftHand() {
        for (hand in listOf("Right", "Left")) {
            val recognizer = GestureRecognizer(GestureConfig(swipeDistance = 0.08f, cooldownMs = 500L))
            val start = recognizer.processFrame(HandFrame(buildHand(originY = 0.65f, pinchGap = 0.01f, handedness = hand), hand, 100L))
            assertNull("Should not fire on initial pinch for $hand", start.action)
            assertTrue("Should detect pinch ring for $hand", start.state.isPinched)

            val move = recognizer.processFrame(HandFrame(buildHand(originY = 0.45f, pinchGap = 0.01f, handedness = hand), hand, 140L))
            assertEquals("Expected SWIPE_UP for $hand", GestureAction.SWIPE_UP, move.action)
            assertTrue("Should latch after firing", move.state.isPinchLatched)

            // Moving further or back down while latched must not double-fire
            val backDown = recognizer.processFrame(HandFrame(buildHand(originY = 0.72f, pinchGap = 0.01f, handedness = hand), hand, 900L))
            assertNull(backDown.action)
        }
    }

    @Test
    fun ringRelease_resetsLatchForNextSwipe() {
        val recognizer = GestureRecognizer(GestureConfig(swipeDistance = 0.08f, cooldownMs = 300L))
        recognizer.processFrame(HandFrame(buildHand(originY = 0.65f, pinchGap = 0.01f), "Right", 100L))
        val first = recognizer.processFrame(HandFrame(buildHand(originY = 0.45f, pinchGap = 0.01f), "Right", 130L))
        assertEquals(GestureAction.SWIPE_UP, first.action)

        // Release ring
        val open = recognizer.processFrame(HandFrame(buildHand(originY = 0.65f, pinchGap = 0.14f), "Right", 300L))
        assertFalse(open.state.isPinched)

        // Pinch again and swipe down after cooldown
        recognizer.processFrame(HandFrame(buildHand(originY = 0.45f, pinchGap = 0.01f), "Right", 460L))
        val second = recognizer.processFrame(HandFrame(buildHand(originY = 0.65f, pinchGap = 0.01f), "Right", 500L))
        assertEquals(GestureAction.SWIPE_DOWN, second.action)
    }

    @Test
    fun horizontalSwipes_fireAndRespectToggle() {
        val enabled = GestureRecognizer(GestureConfig(swipeDistance = 0.08f, swipeHorizontalEnabled = true))
        enabled.processFrame(HandFrame(buildHand(originX = 0.60f, pinchGap = 0.01f), "Right", 100L))
        assertEquals(
            GestureAction.SWIPE_LEFT,
            enabled.processFrame(HandFrame(buildHand(originX = 0.40f, pinchGap = 0.01f), "Right", 140L)).action
        )

        val disabled = GestureRecognizer(GestureConfig(swipeDistance = 0.08f, swipeHorizontalEnabled = false))
        disabled.processFrame(HandFrame(buildHand(originX = 0.60f, pinchGap = 0.01f), "Right", 100L))
        assertNull(disabled.processFrame(HandFrame(buildHand(originX = 0.40f, pinchGap = 0.01f), "Right", 140L)).action)
    }

    @Test
    fun openPalmHold_triggersPlayPauseOnlyAfterHoldDuration() {
        val recognizer = GestureRecognizer(GestureConfig(palmHoldMs = 450L, cooldownMs = 300L))
        val palm = buildHand(
            pinchGap = 0.15f,
            indexExtended = true,
            middleExtended = true,
            ringExtended = true,
            pinkyExtended = true,
            thumbExtended = true
        )

        var t = 100L
        while (t < 550L) {
            val out = recognizer.processFrame(HandFrame(palm, "Right", t))
            assertEquals(HandPose.OPEN_PALM, out.state.pose)
            assertNull("Should not trigger before hold finishes at t=$t", out.action)
            t += 50L
        }
        val fired = recognizer.processFrame(HandFrame(palm, "Right", 550L))
        assertEquals(GestureAction.PLAY_PAUSE, fired.action)
        // Holding past trigger stays latched
        assertNull(recognizer.processFrame(HandFrame(palm, "Right", 600L)).action)
        assertNull(recognizer.processFrame(HandFrame(palm, "Right", 650L)).action)
    }

    @Test
    fun peaceSignHold_triggersLikeDoubleTap() {
        val recognizer = GestureRecognizer(GestureConfig(peaceHoldMs = 350L, cooldownMs = 300L))
        val peace = buildHand(
            pinchGap = 0.15f,
            indexExtended = true,
            middleExtended = true,
            ringExtended = false,
            pinkyExtended = false,
            thumbExtended = false
        )

        var t = 100L
        while (t < 450L) {
            val out = recognizer.processFrame(HandFrame(peace, "Left", t))
            assertEquals(HandPose.PEACE_SIGN, out.state.pose)
            assertNull("Should not trigger before hold finishes at t=$t", out.action)
            t += 50L
        }
        val fired = recognizer.processFrame(HandFrame(peace, "Left", 450L))
        assertEquals(GestureAction.LIKE, fired.action)
    }

    @Test
    fun cooldown_suppressesBackToBackTriggers() {
        val recognizer = GestureRecognizer(GestureConfig(swipeDistance = 0.08f, cooldownMs = 1000L))
        recognizer.processFrame(HandFrame(buildHand(originY = 0.65f, pinchGap = 0.01f), "Right", 100L))
        assertEquals(
            GestureAction.SWIPE_UP,
            recognizer.processFrame(HandFrame(buildHand(originY = 0.45f, pinchGap = 0.01f), "Right", 140L)).action
        )
        // Release and retry inside cooldown window
        recognizer.processFrame(HandFrame(buildHand(originY = 0.65f, pinchGap = 0.14f), "Right", 300L))
        recognizer.processFrame(HandFrame(buildHand(originY = 0.65f, pinchGap = 0.01f), "Right", 400L))
        assertNull(recognizer.processFrame(HandFrame(buildHand(originY = 0.45f, pinchGap = 0.01f), "Right", 450L)).action)
    }

    @Test
    fun handLoss_resetsPinchState() {
        val recognizer = GestureRecognizer(GestureConfig(swipeDistance = 0.08f))
        val start = recognizer.processFrame(HandFrame(buildHand(originY = 0.65f, pinchGap = 0.01f), "Right", 100L))
        assertTrue(start.state.isPinched)

        // Lost hand for > 280ms
        val lost = recognizer.processNoHand(450L)
        assertFalse(lost.state.isHandDetected)

        // Reappearing pinched should establish fresh anchor rather than firing from old anchor
        val reappeared = recognizer.processFrame(HandFrame(buildHand(originY = 0.45f, pinchGap = 0.01f), "Right", 500L))
        assertNull(reappeared.action)
    }
}
