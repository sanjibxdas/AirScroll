package com.airscroll.app.data

import com.airscroll.app.gesture.GestureConfig
import com.airscroll.app.tracking.EngineMode

data class GestureSettings(
    val useFrontCamera: Boolean = true,
    /** Pinch ring threshold normalized by hand scale (higher = easier to trigger ring). */
    val pinchThreshold: Float = 0.40f,
    /** Normalized frame distance required while pinched to fire a swipe immediately. */
    val swipeDistance: Float = 0.075f,
    /** Real touch swipe stroke duration on screen in milliseconds (lower = faster fling). */
    val swipeDurationMs: Long = 125L,
    /** Cooldown between consecutive gesture triggers in milliseconds. */
    val cooldownMs: Long = 420L,
    val swipeDownEnabled: Boolean = true,
    val swipeHorizontalEnabled: Boolean = true,
    val playPauseEnabled: Boolean = true,
    val likeEnabled: Boolean = true,
    val hapticFeedback: Boolean = true,
    val visualPulseFeedback: Boolean = true,
    /** If true, camera tracking pauses automatically outside [allowedPackages]. */
    val perAppFilterEnabled: Boolean = true,
    val allowedPackages: Set<String> = DEFAULT_ALLOWED_PACKAGES,
    /** Inference backend: AUTO selects CPU on Android Go / Unisoc devices to avoid Mali GLES crashes. */
    val engineMode: EngineMode = EngineMode.AUTO,
    /** Target max FPS cap: 0 means uncapped (maximum smooth speed supported by device). */
    val fpsCap: Int = 0,
    /** Enables Glasmio AGSL Liquid Glass optical refraction across UI chrome. */
    val liquidGlassEnabled: Boolean = true,
    /** Reduces backdrop transparency for maximum legibility or lower GPU cost on Go devices. */
    val reduceTransparency: Boolean = false
) {
    fun toGestureConfig(): GestureConfig = GestureConfig(
        pinchThreshold = pinchThreshold,
        swipeDistance = swipeDistance,
        cooldownMs = cooldownMs,
        swipeDownEnabled = swipeDownEnabled,
        swipeHorizontalEnabled = swipeHorizontalEnabled,
        playPauseEnabled = playPauseEnabled,
        likeEnabled = likeEnabled
    )

    companion object {
        val DEFAULT_ALLOWED_PACKAGES = setOf(
            "com.instagram.android",
            "com.google.android.youtube",
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill",
            "com.reddit.frontpage",
            "com.snapchat.android"
        )
    }
}
