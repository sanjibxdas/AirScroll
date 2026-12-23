package com.airscroll.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.airscroll.app.data.SettingsRepository
import com.airscroll.app.tracking.DeviceOptimizationProfile
import com.airscroll.app.tracking.DeviceProfile
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AirScrollApplication : Application() {

    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var deviceProfile: DeviceOptimizationProfile
        private set

    override fun onCreate() {
        super.onCreate()
        installCrashRecorder()
        settingsRepository = SettingsRepository(this)
        deviceProfile = DeviceProfile.detect(this)
        createNotificationChannel()
    }

    private fun installCrashRecorder() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                val report = buildString {
                    appendLine("AirScroll v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                    appendLine("Time: $ts")
                    appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (SDK ${Build.VERSION.SDK_INT})")
                    appendLine("SoC: ${Build.SOC_MODEL} / ${Build.HARDWARE}")
                    appendLine("Thread: ${thread.name}")
                    appendLine()
                    append(sw.toString().take(4000))
                }
                crashLogFile().writeText(report)
            } catch (_: Throwable) {
            } finally {
                defaultHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    fun readLastCrashLog(): String? = try {
        crashLogFile().takeIf { it.exists() && it.length() > 0L }?.readText()
    } catch (_: Throwable) {
        null
    }

    fun clearLastCrashLog() {
        try {
            crashLogFile().delete()
        } catch (_: Throwable) {
        }
    }

    private fun crashLogFile(): File = File(filesDir, "last_crash.txt")

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            TRACKING_CHANNEL_ID,
            getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notif_channel_description)
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val TRACKING_CHANNEL_ID = "airscroll_tracking_channel"
    }
}
