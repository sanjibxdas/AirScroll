package com.airscroll.app.tracking

import org.junit.Assert.assertEquals
import org.junit.Test

class FrameTransformTest {

    @Test
    fun uprightDimensions_swapsAndScalesPortraitCorrectly() {
        val goDims = FrameTransform.uprightDimensions(
            srcWidth = 320,
            srcHeight = 240,
            rotationDegrees = 270,
            maxLongSide = 256
        )
        assertEquals(192, goDims.width)
        assertEquals(256, goDims.height)

        val stdDims = FrameTransform.uprightDimensions(
            srcWidth = 320,
            srcHeight = 240,
            rotationDegrees = 90,
            maxLongSide = 320
        )
        assertEquals(240, stdDims.width)
        assertEquals(320, stdDims.height)
    }

    @Test
    fun mapNormalizedPoint_frontCamera270_matchesRealHandAlignment() {
        // Real points from Poco C71 portrait front camera (rotationDegrees=270, mirrored)
        val wrist = FrameTransform.mapNormalizedPoint(u = 0.39f, v = 0.60f, rotationDegrees = 270, mirrorFrontCamera = true)
        assertEquals(0.40f, wrist.x, 0.01f)
        assertEquals(0.61f, wrist.y, 0.01f)

        val thumb = FrameTransform.mapNormalizedPoint(u = 0.60f, v = 0.80f, rotationDegrees = 270, mirrorFrontCamera = true)
        assertEquals(0.20f, thumb.x, 0.01f)
        assertEquals(0.40f, thumb.y, 0.01f)

        val pinky = FrameTransform.mapNormalizedPoint(u = 0.63f, v = 0.34f, rotationDegrees = 270, mirrorFrontCamera = true)
        assertEquals(0.66f, pinky.x, 0.01f)
        assertEquals(0.37f, pinky.y, 0.01f)

        val middle = FrameTransform.mapNormalizedPoint(u = 0.76f, v = 0.50f, rotationDegrees = 270, mirrorFrontCamera = true)
        assertEquals(0.50f, middle.x, 0.01f)
        assertEquals(0.24f, middle.y, 0.01f)
    }

    @Test
    fun mapNormalizedPoint_rearCamera90_rotatesWithoutMirror() {
        // Top-right in raw sensor (u=0.2, v=0.5) rotated 90 CW -> (x=0.5, y=0.2)
        val top = FrameTransform.mapNormalizedPoint(u = 0.2f, v = 0.5f, rotationDegrees = 90, mirrorFrontCamera = false)
        assertEquals(0.5f, top.x, 0.001f)
        assertEquals(0.2f, top.y, 0.001f)
    }
}
