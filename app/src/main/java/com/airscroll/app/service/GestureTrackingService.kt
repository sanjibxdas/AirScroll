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
import androidx.camera.core.resolutionselector.AspectRatioStrategy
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
import com.airscroll.app.tracking.EngineMode
import com.airscroll.app.tracking.HandTracker
import com.airscroll.app.tracking.RuntimeState
import com.airscroll.app.tracking.TrackingStatus
import com.airscroll.app.ui.MainActivity
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Foreground camera service (Android 13-15+ Go Edition compliant) that tracks hand gestures
 * in the background with zero floating overlay — controlled via notification, app, or QS tile.
 * Initializes MediaPipe off the main thread and adapts resolution/FPS/delegate for low-RAM devices.
 */
class GestureTrackingService : LifecycleService() {

    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread({
            try {
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_MORE_FAVORABLE)
            } catch (_: Throwable) {
            }
            runnable.run()
        }, "AirScroll-Inference").apply {
            isDaemon = true
        }
    }
    private val gestureRecognizer = GestureRecognizer()
    private val isTrackerInitializing = AtomicBoolean(false)

    @Volatile
    private var handTracker: HandTracker? = null
    private var activeEngineMode: EngineMode? = null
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
            val notification = buildNotification("Loading hand tracker…", isPaused = false)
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

    private fun ensureHandTrackerAsync(settings: GestureSettings, onReady: () -> Unit) {
        val app = application as AirScrollApplication
        val desiredMode = settings.engineMode
        val effectiveFpsCap = if (settings.fpsCap > 0) settings.fpsCap else app.deviceProfile.recommendedFpsCap

        val existing = handTracker
        if (existing != null && activeEngineMode == desiredMode) {
            existing.setFpsCap(effectiveFpsCap)
            existing.setFrontCamera(settings.useFrontCamera)
            onReady()
            return
        }

        if (!isTrackerInitializing.compareAndSet(false, true)) return
        RuntimeState.setStatus(TrackingStatus.ACTIVE, "Loading hand tracker…")
        updateNotification(force = true)

        cameraExecutor.execute {
            try {
                handTracker?.close()
                handTracker = null

                val tracker = HandTracker(
                    context = applicationContext,
                    onResult = { frame, fps, _, _ ->
                        RuntimeState.setFps(fps)
                        val currentSettings = latestSettings
                        val output = if (frame != null) {
                            gestureRecognizer.processFrame(frame)
                        } else {
                            gestureRecognizer.processNoHand(SystemClock.uptimeMillis())
                        }
                        output.action?.let { action ->
                            dispatchRecognizedGesture(action, currentSettings)
                        }
                    },
                    onError = { message ->
                        RuntimeState.setStatus(TrackingStatus.ERROR, message)
                        updateNotification(force = true)
                    }
                )
                tracker.setFpsCap(effectiveFpsCap)
                tracker.setFrontCamera(settings.useFrontCamera)

                if (tracker.init(desiredMode, app.deviceProfile)) {
                    handTracker = tracker
                    activeEngineMode = desiredMode
                    ContextCompat.getMainExecutor(this).execute {
                        if (RuntimeState.isServiceRunning.value) {
                            onReady()
                        }
                    }
                } else {
                    tracker.close()
                }
            } finally {
                isTrackerInitializing.set(false)
            }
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
                val effectiveFpsCap = if (inputs.settings.fpsCap > 0) {
                    inputs.settings.fpsCap
                } else {
                    app.deviceProfile.recommendedFpsCap
                }
                handTracker?.setFpsCap(effectiveFpsCap)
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
                ensureHandTrackerAsync(inputs.settings) {
                    bindCamera(desiredLens)
                }
            }
        }
        updateNotification(force = false)
    }

    private fun shouldPauseForAppFilter(settings: GestureSettings, fgPkg: String?): Boolean {
        if (!settings.perAppFilterEnabled) return false
        if (fgPkg == null) return false
        if (fgPkg == packageName) return false
        return fgPkg !in settings.allowedPackages
    }

    private fun bindCamera(lensFacing: Int) {
        if (isCameraBound && boundLensFacing == lensFacing) return
        if (handTracker == null) return

        val app = application as AirScrollApplication
        val profile = app.deviceProfile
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

                // 320x240 on Android Go / Unisoc cuts RAM bandwidth & pixel copy by 4x with zero loss in accuracy
                val resolutionSelector = ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(profile.targetWidth, profile.targetHeight),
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
                val engine = RuntimeState.delegateName.value
                RuntimeState.setStatus(TrackingStatus.ACTIVE, "Tracking active · $camLabel ($engine)")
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
        val old = handTracker
        handTracker = null
        activeEngineMode = null
        cameraExecutor.execute { old?.close() }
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
        val old = handTracker
        handTracker = null
        activeEngineMode = null
        old?.close()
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
