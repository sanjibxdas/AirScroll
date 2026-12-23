package com.airscroll.app.tracking

import com.airscroll.app.gesture.Point2D

/**
 * Pure-Kotlin mirror of the Android Canvas Matrix transform used by [HandTracker]
 * to rotate and front-mirror raw camera sensor frames into upright portrait space.
 *
 * Kept separate so unit tests can mathematically verify alignment for all sensor
 * rotations (0, 90, 180, 270) and front/rear cameras.
 */
object FrameTransform {

    data class Dimensions(val width: Int, val height: Int)

    fun uprightDimensions(
        srcWidth: Int,
        srcHeight: Int,
        rotationDegrees: Int,
        maxLongSide: Int
    ): Dimensions {
        val normRot = ((rotationDegrees % 360) + 360) % 360
        val swapped = normRot == 90 || normRot == 270
        val rotW = if (swapped) srcHeight else srcWidth
        val rotH = if (swapped) srcWidth else srcHeight
        val longSide = maxOf(rotW, rotH).coerceAtLeast(1)
        return if (longSide > maxLongSide && maxLongSide > 0) {
            val scale = maxLongSide.toFloat() / longSide.toFloat()
            Dimensions(
                width = (rotW * scale).toInt().coerceAtLeast(1),
                height = (rotH * scale).toInt().coerceAtLeast(1)
            )
        } else {
            Dimensions(width = rotW, height = rotH)
        }
    }

    /**
     * Transforms a normalized point (u, v) in raw unrotated sensor space [0..1]
     * into normalized upright display-aligned space [0..1], matching:
     * translate(-srcW/2, -srcH/2) -> rotateCW(rotationDegrees) -> optional mirrorX -> scale -> translate(dstW/2, dstH/2).
     */
    fun mapNormalizedPoint(
        u: Float,
        v: Float,
        rotationDegrees: Int,
        mirrorFrontCamera: Boolean
    ): Point2D {
        val cx = u - 0.5f
        val cy = v - 0.5f
        val normRot = ((rotationDegrees % 360) + 360) % 360

        // Android Canvas positive rotation is clockwise in Y-down coordinates
        val (rx, ry) = when (normRot) {
            90 -> -cy to cx
            180 -> -cx to -cy
            270 -> cy to -cx
            else -> cx to cy
        }

        val fx = if (mirrorFrontCamera) -rx else rx
        return Point2D(
            x = (fx + 0.5f).coerceIn(0f, 1f),
            y = (ry + 0.5f).coerceIn(0f, 1f)
        )
    }
}
