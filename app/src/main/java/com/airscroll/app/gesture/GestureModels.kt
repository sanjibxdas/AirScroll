package com.airscroll.app.gesture

enum class GestureAction(val label: String, val shortLabel: String) {
    SWIPE_UP("Swipe Up · Next Reel", "Swipe Up"),
    SWIPE_DOWN("Swipe Down · Prev Reel", "Swipe Down"),
    SWIPE_LEFT("Swipe Left · Next Story", "Swipe Left"),
    SWIPE_RIGHT("Swipe Right · Prev Story", "Swipe Right"),
    PLAY_PAUSE("Play / Pause · Tap", "Play/Pause"),
    LIKE("Like · Double Tap", "Like")
}

enum class HandPose {
    NONE,
    PINCH_RING,
    OPEN_PALM,
    PEACE_SIGN
}

data class Point2D(val x: Float, val y: Float)

/**
 * Display-aligned normalized hand landmarks ([0..1] in upright portrait view,
 * horizontally mirrored for front camera so +x is screen right and +y is screen down).
 */
data class HandFrame(
    val landmarks: List<Point2D>,
    val handedness: String,
    val timestampMs: Long
)

data class GestureConfig(
    val pinchThreshold: Float = 0.40f,
    val swipeDistance: Float = 0.075f,
    val cooldownMs: Long = 420L,
    val swipeDownEnabled: Boolean = true,
    val swipeHorizontalEnabled: Boolean = true,
    val playPauseEnabled: Boolean = true,
    val likeEnabled: Boolean = true,
    val palmHoldMs: Long = 700L,
    val peaceHoldMs: Long = 500L,
    /** Suppresses pause/like poses briefly after any swipe so relaxing the hand never pauses the reel. */
    val postSwipePoseGraceMs: Long = 1200L
)

data class GestureDebugState(
    val landmarks: List<Point2D> = emptyList(),
    val handedness: String = "",
    val isHandDetected: Boolean = false,
    val isPinched: Boolean = false,
    val isPinchLatched: Boolean = false,
    val normalizedPinch: Float = 1f,
    val ringPoint: Point2D? = null,
    val anchorPoint: Point2D? = null,
    val swipeProgress: Float = 0f,
    val dominantAxis: String = "",
    val pose: HandPose = HandPose.NONE,
    val holdProgress: Float = 0f,
    val inCooldown: Boolean = false,
    val lastAction: GestureAction? = null,
    val lastActionTimeMs: Long = 0L
)

data class RecognitionOutput(
    val action: GestureAction?,
    val state: GestureDebugState
)

object HandLandmarkIndex {
    const val WRIST = 0
    const val THUMB_CMC = 1
    const val THUMB_MCP = 2
    const val THUMB_IP = 3
    const val THUMB_TIP = 4
    const val INDEX_MCP = 5
    const val INDEX_PIP = 6
    const val INDEX_DIP = 7
    const val INDEX_TIP = 8
    const val MIDDLE_MCP = 9
    const val MIDDLE_PIP = 10
    const val MIDDLE_DIP = 11
    const val MIDDLE_TIP = 12
    const val RING_MCP = 13
    const val RING_PIP = 14
    const val RING_DIP = 15
    const val RING_TIP = 16
    const val PINKY_MCP = 17
    const val PINKY_PIP = 18
    const val PINKY_DIP = 19
    const val PINKY_TIP = 20

    val CONNECTIONS: List<Pair<Int, Int>> = listOf(
        WRIST to THUMB_CMC, THUMB_CMC to THUMB_MCP, THUMB_MCP to THUMB_IP, THUMB_IP to THUMB_TIP,
        WRIST to INDEX_MCP, INDEX_MCP to INDEX_PIP, INDEX_PIP to INDEX_DIP, INDEX_DIP to INDEX_TIP,
        WRIST to MIDDLE_MCP, MIDDLE_MCP to MIDDLE_PIP, MIDDLE_PIP to MIDDLE_DIP, MIDDLE_DIP to MIDDLE_TIP,
        WRIST to RING_MCP, RING_MCP to RING_PIP, RING_PIP to RING_DIP, RING_DIP to RING_TIP,
        WRIST to PINKY_MCP, PINKY_MCP to PINKY_PIP, PINKY_PIP to PINKY_DIP, PINKY_DIP to PINKY_TIP,
        INDEX_MCP to MIDDLE_MCP, MIDDLE_MCP to RING_MCP, RING_MCP to PINKY_MCP
    )
}
