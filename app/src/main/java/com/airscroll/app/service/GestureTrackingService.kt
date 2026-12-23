package com.airscroll.app.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.SystemClock
import android.service.quicksettings.TileService
import android.util.Log
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.airscroll.app.AirScrollApplication
import com.airscroll.app.R
import com.airscroll.app.data.GestureSettings
import com.airscroll.app.gesture.GestureAction
import com.airscroll.app.gesture.GestureRecognizer
import com.airscroll.app.tracking.HandTracker
import com.airscroll.app.tracking.RuntimeState
import com.airscroll.app.tracking.TrackingStatus
import com.airscroll.app.ui.MainActivity
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Foreground camera service (Android 13-15 compliant) that tracks hand gestures in the background
 * with zero floating overlay — controlled via the persistent notification, main app, or QS tile.
 */
class GestureTrackingService : LifecycleService() {

    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val gestureRecognizer = GestureRecognizer()
    private var handTracker: HandTracker? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private var isCameraBound = false
    private var boundLensFacing: Int = -1
    private var isForegroundStarted = false

    @Volatile
    private var latestSettings: GestureSettings = GestureSettings()
    private var lastNotificationUpdateMs = 0L

    override fun onCreate() {
        super.onCreate()
        observeState()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_STOP -> {
                stopTracking()
                return START_NOT_STICKY
            }

            ACTION_TOGGLE_PAUSE -> {
                val nextPaused = !RuntimeState.isManuallyPaused.value
                RuntimeState.setManuallyPaused(nextPaused)
                updateNotification(force = true)
                return START_STICKY
            }

            ACTION_START, null -> {
                if (!startForegroundSafe()) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                if (!RuntimeState.isServiceRunning.value) {
                    RuntimeState.setServiceRunning(true)
                    RuntimeState.setManuallyPaused(false)
                    ensureHandTracker()
                    requestTileRefresh()
                }
                evaluateCameraBinding()
            }
        }
        return START_STICKY
    }

    private fun startForegroundSafe(): Boolean {
        if (isForegroundStarted) return true
        val hasCameraPermission = ContextCompat.checkSelfPermission(
            this,
            android.Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasCameraPermission) {
            RuntimeState.setStatus(TrackingStatus.ERROR, "Camera permission required")
            return false
        }
        return try {
            val notification = buildNotification("Initializing hand tracking…", isPaused = false)
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
            )
            isForegroundStarted = true
            true
        } catch (t: Throwable) {
            Log.e(TAG, "Unable to start foreground camera service", t)
            RuntimeState.setStatus(
                TrackingStatus.ERROR,
                "Open AirScroll to start camera tracking"
            )
            false
        }
    }

    private fun ensureHandTracker() {
        if (handTracker != null) return
        val tracker = HandTracker(
            context = applicationContext,
            onResult = { frame, fps, _ ->
                RuntimeState.setFps(fps)
                val settings = latestSettings
                val output = if (frame != null) {
                    gestureRecognizer.processFrame(frame)
                } else {
                    gestureRecognizer.processNoHand(SystemClock.uptimeMillis())
                }
                output.action?.let { action ->
                    dispatchRecognizedGesture(action, settings)
                }
            },
            onError = { message ->
                RuntimeState.setStatus(TrackingStatus.ERROR, message)
                updateNotification(force = true)
            }
        )
        if (tracker.init()) {
            handTracker = tracker
        } else {
            tracker.close()
        }
    }

    private fun dispatchRecognizedGesture(action: GestureAction, settings: GestureSettings) {
        val now = SystemClock.uptimeMillis()
        val service = AirScrollAccessibilityService.instance
        if (service == null) {
            RuntimeState.setStatus(
                TrackingStatus.ERROR,
                "Enable AirScroll in Accessibility settings"
            )
            updateNotification(force = true)
            return
        }
        val dispatched = service.performAction(
            action = action,
            swipeDurationMs = settings.swipeDurationMs,
            hapticEnabled = settings.hapticFeedback
        )
        if (dispatched) {
            RuntimeState.recordGestureFired(action, now)
            if (settings.visualPulseFeedback) {
                flashNotificationAction(action)
            }
        }
    }

    private fun observeState() {
        val app = application as AirScrollApplication
        lifecycleScope.launch {
            combine(
                app.settingsRepository.settings,
                RuntimeState.foregroundPackage,
                RuntimeState.isManuallyPaused,
                RuntimeState.isTestScreenOpen
            ) { settings, fgPkg, paused, testOpen ->
                ServiceInputs(settings, fgPkg, paused, testOpen)
            }.collect { inputs ->
                latestSettings = inputs.settings
                gestureRecognizer.updateConfig(inputs.settings.toGestureConfig())
                handTracker?.setFrontCamera(inputs.settings.useFrontCamera)
                if (RuntimeState.isServiceRunning.value) {
                    evaluateCameraBinding(inputs)
                }
            }
        }
    }

    private data class ServiceInputs(
        val settings: GestureSettings,
        val foregroundPackage: String?,
        val manuallyPaused: Boolean,
        val testScreenOpen: Boolean
    )

    private fun evaluateCameraBinding(
        inputs: ServiceInputs = ServiceInputs(
            settings = latestSettings,
            foregroundPackage = RuntimeState.foregroundPackage.value,
            manuallyPaused = RuntimeState.isManuallyPaused.value,
            testScreenOpen = RuntimeState.isTestScreenOpen.value
        )
    ) {
        if (!isForegroundStarted) return

        when {
            inputs.testScreenOpen -> {
                unbindCamera()
                RuntimeState.setStatus(
                    TrackingStatus.PAUSED_TEST_SCREEN,
                    "Paused while Live Test camera is open"
                )
            }

            inputs.manuallyPaused -> {
                unbindCamera()
                RuntimeState.setStatus(TrackingStatus.PAUSED_MANUAL, "Paused")
            }

            shouldPauseForAppFilter(inputs.settings, inputs.foregroundPackage) -> {
                unbindCamera()
                RuntimeState.setStatus(
                    TrackingStatus.PAUSED_APP_FILTER,
                    "Standby · Waiting for selected app"
                )
            }

            else -> {
                val desiredLens = if (inputs.settings.useFrontCamera) {
                    CameraSelector.LENS_FACING_FRONT
                } else {
                    CameraSelector.LENS_FACING_BACK
                }
                bindCamera(desiredLens)
            }
        }
        updateNotification(force = false)
    }

    private fun shouldPauseForAppFilter(settings: GestureSettings, fgPkg: String?): Boolean {
        if (!settings.perAppFilterEnabled) return false
        if (fgPkg == null) return false // Until first window event arrives, keep ready
        if (fgPkg == packageName) return false // Keep active if user is briefly inspecting Home
        return fgPkg !in settings.allowedPackages
    }

    private fun bindCamera(lensFacing: Int) {
        if (isCameraBound && boundLensFacing == lensFacing) return
        ensureHandTracker()
        if (handTracker == null) return

        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            if (!RuntimeState.isServiceRunning.value) return@addListener
            try {
                val provider = providerFuture.get()
                cameraProvider = provider
                provider.unbindAll()

                val selector = CameraSelector.Builder()
                    .requireLensFacing(lensFacing)
                    .build()

                val resolutionSelector = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(480, 640),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                        )
                    )
                    .build()

                val imageAnalysis = ImageAnalysis.Builder()
                    .setResolutionSelector(resolutionSelector)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .build()

                val isFront = lensFacing == CameraSelector.LENS_FACING_FRONT
                imageAnalysis.setAnalyzer(cameraExecutor) { imageProxy ->
                    handTracker?.analyzeFrame(imageProxy, isFront) ?: imageProxy.close()
                }

                provider.bindToLifecycle(this, selector, imageAnalysis)
                isCameraBound = true
                boundLensFacing = lensFacing
                val camLabel = if (isFront) "Front camera" else "Rear camera"
                RuntimeState.setStatus(TrackingStatus.ACTIVE, "Tracking active · $camLabel")
                updateNotification(force = true)
            } catch (t: Throwable) {
                isCameraBound = false
                boundLensFacing = -1
                Log.e(TAG, "Failed to bind background camera", t)
                RuntimeState.setStatus(
                    TrackingStatus.ERROR,
                    "Camera unavailable · Open AirScroll to resume"
                )
                updateNotification(force = true)
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun unbindCamera() {
        if (!isCameraBound) return
        try {
            cameraProvider?.unbindAll()
        } catch (_: Throwable) {
        }
        isCameraBound = false
        boundLensFacing = -1
        gestureRecognizer.reset()
        RuntimeState.setFps(0)
    }

    private fun flashNotificationAction(action: GestureAction) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastNotificationUpdateMs < 900L) return
        lastNotificationUpdateMs = now
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.notify(
            NOTIFICATION_ID,
            buildNotification("Triggered: ${action.shortLabel}", RuntimeState.isManuallyPaused.value)
        )
    }

    private fun updateNotification(force: Boolean) {
        if (!isForegroundStarted) return
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastNotificationUpdateMs < 1000L) return
        lastNotificationUpdateMs = now
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.notify(
            NOTIFICATION_ID,
            buildNotification(RuntimeState.statusMessage.value, RuntimeState.isManuallyPaused.value)
        )
    }

    private fun buildNotification(contentText: String, isPaused: Boolean): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            100,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val pauseIntent = PendingIntent.getService(
            this,
            101,
            Intent(this, GestureTrackingService::class.java).apply {
                action = ACTION_TOGGLE_PAUSE
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this,
            102,
            Intent(this, GestureTrackingService::class.java).apply {
                action = ACTION_STOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val pauseLabel = if (isPaused) "Resume" else "Pause"

        return NotificationCompat.Builder(this, AirScrollApplication.TRACKING_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_airscroll_mono)
            .setContentTitle("AirScroll")
            .setContentText(contentText)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent)
            .addAction(0, pauseLabel, pauseIntent)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    private fun stopTracking() {
        unbindCamera()
        handTracker?.close()
        handTracker = null
        RuntimeState.setServiceRunning(false)
        isForegroundStarted = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        requestTileRefresh()
        stopSelf()
    }

    private fun requestTileRefresh() {
        try {
            TileService.requestListeningState(
                this,
                ComponentName(this, AirScrollTileService::class.java)
            )
        } catch (_: Throwable) {
        }
    }

    override fun onBind(intent: Intent): IBinder? {
        super.onBind(intent)
        return null
    }

    override fun onDestroy() {
        unbindCamera()
        handTracker?.close()
        handTracker = null
        cameraExecutor.shutdown()
        RuntimeState.setServiceRunning(false)
        requestTileRefresh()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "AirScrollService"
        private const val NOTIFICATION_ID = 4201
        const val ACTION_START = "com.airscroll.app.action.START"
        const val ACTION_STOP = "com.airscroll.app.action.STOP"
        const val ACTION_TOGGLE_PAUSE = "com.airscroll.app.action.TOGGLE_PAUSE"

        fun start(context: Context) {
            val intent = Intent(context, GestureTrackingService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, GestureTrackingService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
