package com.airscroll.app.tracking

import android.app.ActivityManager
import android.content.Context
import android.os.Build

enum class EngineMode(val label: String) {
    AUTO("Auto"),
    CPU("CPU"),
    GPU("GPU")
}

data class DeviceOptimizationProfile(
    val isLowRamGoDevice: Boolean,
    val isUnisocOrBudgetGpu: Boolean,
    val useLightweightPipeline: Boolean,
    val recommendedDelegateLabel: String,
    val recommendedFpsCap: Int,
    val targetWidth: Int,
    val targetHeight: Int,
    val summaryLabel: String
)

object DeviceProfile {

    fun detect(context: Context): DeviceOptimizationProfile {
        val am = context.getSystemService(ActivityManager::class.java)
        val isLowRam = am?.isLowRamDevice == true

        val socHints = buildString {
            append(Build.SOC_MODEL)
            append(' ')
            append(Build.SOC_MANUFACTURER)
            append(' ')
            append(Build.HARDWARE)
            append(' ')
            append(Build.BOARD)
            append(' ')
            append(Build.MODEL)
        }.lowercase()

        val isUnisoc = listOf(
            "unisoc", "spreadtrum", "sprd", "ums9230", "t7250",
            "t615", "t606", "t616", "t612", "t610", "s9863", "sc9863",
            "c71", "serenity"
        ).any { socHints.contains(it) }

        val lightweight = isLowRam || isUnisoc
        val reason = when {
            isLowRam && isUnisoc -> "Go + Unisoc"
            isLowRam -> "Android Go"
            isUnisoc -> "Unisoc tuned"
            else -> "Standard"
        }

        return DeviceOptimizationProfile(
            isLowRamGoDevice = isLowRam,
            isUnisocOrBudgetGpu = isUnisoc,
            useLightweightPipeline = lightweight,
            recommendedDelegateLabel = if (lightweight) "CPU" else "GPU",
            recommendedFpsCap = if (lightweight) 20 else 30,
            targetWidth = if (lightweight) 320 else 480,
            targetHeight = if (lightweight) 240 else 640,
            summaryLabel = if (lightweight) "$reason · CPU · Low RAM" else "High Performance"
        )
    }
}
