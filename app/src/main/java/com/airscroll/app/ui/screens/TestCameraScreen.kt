package com.airscroll.app.ui.screens

import android.os.Process
import android.os.SystemClock
import android.util.Size
import android.view.Surface
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as ComposeSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.airscroll.app.data.GestureSettings
import com.airscroll.app.gesture.GestureAction
import com.airscroll.app.gesture.GestureDebugState
import com.airscroll.app.gesture.GestureRecognizer
import com.airscroll.app.gesture.HandLandmarkIndex
import com.airscroll.app.gesture.HandPose
import com.airscroll.app.tracking.DeviceOptimizationProfile
import com.airscroll.app.tracking.EngineMode
import com.airscroll.app.tracking.HandTracker
import com.airscroll.app.tracking.RuntimeState
import com.airscroll.app.ui.theme.AirScrollColors
import com.kyant.shapes.Capsule
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.GlasmioToolbarActionGroup
import io.github.neoruaa.glasmio.glass.GlasmioToolbarActionStyle
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.scaffold.GlasmioContentUnavailableAction
import io.github.neoruaa.glasmio.scaffold.GlasmioContentUnavailableConfiguration
import io.github.neoruaa.glasmio.scaffold.GlasmioContentUnavailableView
import io.github.neoruaa.glasmio.ui.GlasmioCard
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import io.github.neoruaa.glasmio.ui.GlasmioMenu
import io.github.neoruaa.glasmio.ui.GlasmioMenuItem
import io.github.neoruaa.glasmio.ui.GlasmioMenuSeparator
import kotlinx.coroutines.delay
import java.util.concurrent.Executors

@Composable
fun TestCameraScreen(
    settings: GestureSettings,
    deviceProfile: DeviceOptimizationProfile,
    hasCameraPermission: Boolean,
    bottomPadding: Dp,
    onRequestCamera: () -> Unit,
    onToggleCameraFacing: () -> Unit,
    onUpdateEngineMode: (EngineMode) -> Unit
) {
    val glassColors = LocalGlassColors.current

    if (!hasCameraPermission) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = bottomPadding),
            contentAlignment = Alignment.Center
        ) {
            GlasmioContentUnavailableView(
                configuration = GlasmioContentUnavailableConfiguration(
                    text = "Camera Permission Needed",
                    secondaryText = "Grant camera access to visualize your upright hand skeleton and calibrate gestures.",
                    systemName = "camera.fill",
                    button = GlasmioContentUnavailableAction("Allow Camera", onRequestCamera)
                )
            )
        }
        return
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val analyzerExecutor = remember {
        Executors.newSingleThreadExecutor { runnable ->
            Thread({
                try {
                    Process.setThreadPriority(Process.THREAD_PRIORITY_MORE_FAVORABLE)
                } catch (_: Throwable) {
                }
                runnable.run()
            }, "AirScroll-TestCam").apply { isDaemon = true }
        }
    }
    val recognizer = remember { GestureRecognizer(settings.toGestureConfig()) }
    val previewView = remember {
        PreviewView(context).apply {
            // Hardware SurfaceView overlay (zero GPU copy vs TextureView) — much smoother on Mali-G57 MP1
            implementationMode = PreviewView.ImplementationMode.PERFORMANCE
            scaleType = PreviewView.ScaleType.FIT_CENTER
        }
    }

    var debugState by remember { mutableStateOf(GestureDebugState()) }
    var fps by remember { mutableIntStateOf(0) }
    var frameAspectRatio by remember { mutableFloatStateOf(3f / 4f) }
    var delegateName by remember { mutableStateOf(deviceProfile.recommendedDelegateLabel) }
    var isModelReady by remember { mutableStateOf(false) }
    var lastTriggered by remember { mutableStateOf<GestureAction?>(null) }
    var lastTriggeredAt by remember { mutableStateOf(0L) }
    var flashActive by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }

    val effectiveFpsCap = if (settings.fpsCap > 0) settings.fpsCap else deviceProfile.recommendedFpsCap

    LaunchedEffect(lastTriggeredAt) {
        if (lastTriggeredAt > 0L) {
            flashActive = true
            delay(1000L)
            flashActive = false
        }
    }

    LaunchedEffect(settings) {
        recognizer.updateConfig(settings.toGestureConfig())
    }

    val tracker = remember {
        HandTracker(
            context = context.applicationContext,
            onResult = { frame, currentFps, delegate, aspect ->
                if (fps != currentFps) fps = currentFps
                if (delegateName != delegate) delegateName = delegate
                if (aspect > 0.2f && kotlin.math.abs(frameAspectRatio - aspect) > 0.01f) {
                    frameAspectRatio = aspect
                }
                val output = if (frame != null) {
                    recognizer.processFrame(frame)
                } else {
                    recognizer.processNoHand(SystemClock.uptimeMillis())
                }
                debugState = output.state
                output.action?.let { action ->
                    lastTriggered = action
                    lastTriggeredAt = SystemClock.uptimeMillis()
                }
            },
            onError = { message ->
                errorText = message
            }
        )
    }

    LaunchedEffect(effectiveFpsCap) {
        tracker.setFpsCap(effectiveFpsCap)
    }

    LaunchedEffect(settings.engineMode) {
        isModelReady = false
        errorText = null
        analyzerExecutor.execute {
            val ok = tracker.init(settings.engineMode, deviceProfile)
            ContextCompat.getMainExecutor(context).execute {
                isModelReady = ok
            }
        }
    }

    DisposableEffect(Unit) {
        RuntimeState.setTestScreenOpen(true)
        onDispose {
            try {
                cameraProviderRef?.unbindAll()
            } catch (_: Throwable) {
            }
            tracker.close()
            analyzerExecutor.shutdown()
            RuntimeState.setTestScreenOpen(false)
        }
    }

    LaunchedEffect(settings.useFrontCamera) {
        errorText = null
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val provider = future.get()
                cameraProviderRef = provider
                provider.unbindAll()

                val lensFacing = if (settings.useFrontCamera) {
                    CameraSelector.LENS_FACING_FRONT
                } else {
                    CameraSelector.LENS_FACING_BACK
                }
                val selector = CameraSelector.Builder()
                    .requireLensFacing(lensFacing)
                    .build()

                val targetRotation = previewView.display?.rotation ?: Surface.ROTATION_0

                val previewResolution = ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .build()

                val preview = Preview.Builder()
                    .setResolutionSelector(previewResolution)
                    .setTargetRotation(targetRotation)
                    .build()
                    .also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }

                val resolutionSelector = ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(deviceProfile.targetWidth, deviceProfile.targetHeight),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                        )
                    )
                    .build()

                val imageAnalysis = ImageAnalysis.Builder()
                    .setResolutionSelector(resolutionSelector)
                    .setTargetRotation(targetRotation)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .build()

                val isFront = settings.useFrontCamera
                imageAnalysis.setAnalyzer(analyzerExecutor) { proxy ->
                    tracker.analyzeFrame(proxy, isFront)
                }

                provider.bindToLifecycle(lifecycleOwner, selector, preview, imageAnalysis)
            } catch (t: Throwable) {
                errorText = "Unable to open camera: ${t.message}"
            }
        }, ContextCompat.getMainExecutor(context))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // PreviewView and Canvas share the exact upright frame aspect ratio for pixel-locked landmarks
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center)
                .padding(bottom = 52.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(frameAspectRatio.coerceIn(0.45f, 1.5f))
            ) {
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize()
                )

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    val lm = debugState.landmarks
                    if (lm.size >= 21) {
                        for ((a, b) in HandLandmarkIndex.CONNECTIONS) {
                            val pa = Offset(lm[a].x * w, lm[a].y * h)
                            val pb = Offset(lm[b].x * w, lm[b].y * h)
                            drawLine(
                                color = if (debugState.isPinched) AirScrollColors.Cyan else AirScrollColors.Violet,
                                start = pa,
                                end = pb,
                                strokeWidth = 5f,
                                cap = StrokeCap.Round
                            )
                        }
                        lm.forEachIndexed { idx, p ->
                            val isTip = idx == HandLandmarkIndex.THUMB_TIP || idx == HandLandmarkIndex.INDEX_TIP
                            drawCircle(
                                color = if (isTip) AirScrollColors.Cyan else Color.White,
                                radius = if (isTip) 12f else 6f,
                                center = Offset(p.x * w, p.y * h)
                            )
                        }
                    }

                    val anchor = debugState.anchorPoint
                    val ring = debugState.ringPoint
                    if (debugState.isPinched && anchor != null && ring != null) {
                        val anchorPx = Offset(anchor.x * w, anchor.y * h)
                        val ringPx = Offset(ring.x * w, ring.y * h)
                        val thresholdRadius = settings.swipeDistance * minOf(w, h)

                        drawCircle(
                            color = AirScrollColors.Cyan.copy(alpha = 0.25f),
                            radius = thresholdRadius,
                            center = anchorPx,
                            style = Stroke(width = 3f)
                        )
                        drawLine(
                            color = if (debugState.isPinchLatched) AirScrollColors.Emerald else AirScrollColors.Cyan,
                            start = anchorPx,
                            end = ringPx,
                            strokeWidth = 8f,
                            cap = StrokeCap.Round
                        )
                        drawCircle(
                            color = if (debugState.isPinchLatched) AirScrollColors.Emerald else AirScrollColors.Cyan,
                            radius = 24f,
                            center = ringPx,
                            style = Stroke(width = 5f)
                        )
                    }

                    if (debugState.holdProgress > 0f) {
                        val center = Offset(w * 0.5f, h * 0.5f)
                        val arcSize = 150f
                        drawArc(
                            color = if (debugState.pose == HandPose.PEACE_SIGN) AirScrollColors.Rose else AirScrollColors.Emerald,
                            startAngle = -90f,
                            sweepAngle = debugState.holdProgress * 360f,
                            useCenter = false,
                            topLeft = Offset(center.x - arcSize / 2f, center.y - arcSize / 2f),
                            size = ComposeSize(arcSize, arcSize),
                            style = Stroke(width = 10f, cap = StrokeCap.Round)
                        )
                    }
                }
            }
        }

        // Top Liquid Glass HUD bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassSurface(shape = Capsule()) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$fps FPS",
                        style = IosTypography.caption1,
                        color = AirScrollColors.Cyan,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isModelReady) delegateName else "Loading…",
                        style = IosTypography.caption1,
                        color = glassColors.secondaryContent
                    )
                    if (debugState.isHandDetected && debugState.handedness.isNotBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = debugState.handedness,
                            style = IosTypography.caption1,
                            color = AirScrollColors.Violet,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            GlasmioToolbarActionGroup(style = GlasmioToolbarActionStyle.Merged) {
                GlasmioIconButton(onClick = onToggleCameraFacing) {
                    SfIcon("camera.rotate.fill", contentDescription = "Switch camera")
                }
                GlasmioMenu(
                    expanded = menuExpanded,
                    onExpandedChange = { menuExpanded = it },
                    itemCount = 4,
                    separatorCount = 1,
                    reserveCheckmarkSpace = true,
                    anchor = { open ->
                        GlasmioIconButton(onClick = open) {
                            SfIcon("ellipsis", contentDescription = "Camera options")
                        }
                    }
                ) { backdrop, close ->
                    GlasmioMenuItem(
                        title = if (settings.useFrontCamera) "Switch to Rear Camera" else "Switch to Front Camera",
                        onClick = { close(); onToggleCameraFacing() },
                        systemName = "camera.rotate.fill",
                        backdrop = backdrop
                    )
                    GlasmioMenuSeparator()
                    EngineMode.entries.forEach { mode ->
                        val label = if (mode == EngineMode.AUTO) {
                            "Auto (${deviceProfile.recommendedDelegateLabel})"
                        } else mode.label
                        GlasmioMenuItem(
                            title = label,
                            onClick = { close(); onUpdateEngineMode(mode) },
                            checked = settings.engineMode == mode,
                            backdrop = backdrop
                        )
                    }
                }
            }
        }

        // Gesture triggered flash capsule
        if (flashActive && lastTriggered != null) {
            GlassSurface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
                shape = Capsule(),
                emphasis = GlassEmphasis.Prominent
            ) {
                Text(
                    text = lastTriggered!!.label,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                    style = IosTypography.headline,
                    color = Color(0xFF041016),
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        // Bottom Liquid Glass Telemetry Card cleared above GlasmioNavigationBar
        GlasmioCard(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = bottomPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        color = AirScrollColors.Coral,
                        style = IosTypography.footnote
                    )
                } else if (!isModelReady) {
                    Text(
                        text = "Loading hand tracking model…",
                        color = AirScrollColors.Cyan,
                        style = IosTypography.subheadline,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Lightweight ${deviceProfile.inferenceMaxLongSide}px upright pipeline ready",
                        style = IosTypography.footnote,
                        color = glassColors.secondaryContent
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when (debugState.pose) {
                                HandPose.PINCH_RING -> if (debugState.isPinchLatched) {
                                    "Ring fired · Open fingers to reset"
                                } else {
                                    "Ring locked · Move ${debugState.dominantAxis.ifBlank { "hand" }}"
                                }
                                HandPose.OPEN_PALM -> "Aligned palm · Hold to Play/Pause"
                                HandPose.PEACE_SIGN -> "Peace sign · Hold to Like"
                                HandPose.NONE -> if (debugState.isHandDetected) {
                                    "Hand locked · Pinch ring to scroll"
                                } else {
                                    "Show your left or right hand"
                                }
                            },
                            style = IosTypography.subheadline,
                            color = if (debugState.isPinched) AirScrollColors.Cyan else glassColors.content,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Pinch ${(debugState.normalizedPinch * 100).toInt()}%",
                            style = IosTypography.caption1,
                            color = glassColors.secondaryContent
                        )
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = if (debugState.isPinched) {
                            "Swipe progress: ${(debugState.swipeProgress * 100).toInt().coerceAtMost(100)}%"
                        } else if (lastTriggered != null) {
                            "Last detected: ${lastTriggered!!.label}"
                        } else {
                            "Relaxed or downward hands are ignored automatically."
                        },
                        style = IosTypography.footnote,
                        color = glassColors.secondaryContent
                    )
                }
            }
        }
    }
}
