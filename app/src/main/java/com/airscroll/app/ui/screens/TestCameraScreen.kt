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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as ComposeSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.airscroll.app.tracking.HandTracker
import com.airscroll.app.tracking.RuntimeState
import com.airscroll.app.ui.theme.AirScrollColors
import kotlinx.coroutines.delay
import java.util.concurrent.Executors

@Composable
fun TestCameraScreen(
    settings: GestureSettings,
    deviceProfile: DeviceOptimizationProfile,
    hasCameraPermission: Boolean,
    onRequestCamera: () -> Unit,
    onToggleCameraFacing: () -> Unit
) {
    if (!hasCameraPermission) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Rounded.CameraAlt,
                    contentDescription = null,
                    tint = AirScrollColors.Cyan,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Camera Permission Needed",
                    style = MaterialTheme.typography.titleLarge,
                    color = AirScrollColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Grant camera access to visualize your hand skeleton and calibrate gestures.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AirScrollColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onRequestCamera,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AirScrollColors.Cyan,
                        contentColor = Color(0xFF061018)
                    )
                ) {
                    Text("Allow Camera", fontWeight = FontWeight.Bold)
                }
            }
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

    Box(modifier = Modifier.fillMaxSize().background(AirScrollColors.Background)) {
        // PreviewView and Canvas share the exact upright frame aspect ratio for pixel-locked landmarks
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center)
                .padding(bottom = 44.dp)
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
                            color = if (debugState.pose == HandPose.PEACE_SIGN) Color(0xFFF43F5E) else AirScrollColors.Emerald,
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

        // Top HUD bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = AirScrollColors.Background.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, AirScrollColors.Border)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$fps FPS",
                        style = MaterialTheme.typography.labelMedium,
                        color = AirScrollColors.Cyan,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isModelReady) delegateName else "Loading…",
                        style = MaterialTheme.typography.labelSmall,
                        color = AirScrollColors.TextSecondary
                    )
                    if (debugState.isHandDetected && debugState.handedness.isNotBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = debugState.handedness,
                            style = MaterialTheme.typography.labelSmall,
                            color = AirScrollColors.Violet,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            IconButton(
                onClick = onToggleCameraFacing,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(AirScrollColors.Background.copy(alpha = 0.78f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.Cameraswitch,
                    contentDescription = "Switch camera",
                    tint = AirScrollColors.TextPrimary
                )
            }
        }

        if (flashActive && lastTriggered != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
                shape = RoundedCornerShape(20.dp),
                color = AirScrollColors.Cyan.copy(alpha = 0.90f)
            ) {
                Text(
                    text = lastTriggered!!.label,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFF061018),
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(20.dp),
            color = AirScrollColors.Background.copy(alpha = 0.86f),
            border = BorderStroke(
                1.dp,
                if (debugState.isPinched) AirScrollColors.Cyan else AirScrollColors.Border
            )
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        color = AirScrollColors.Coral,
                        style = MaterialTheme.typography.bodySmall
                    )
                } else if (!isModelReady) {
                    Text(
                        text = "Loading hand tracking model…",
                        color = AirScrollColors.Cyan,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Lightweight ${deviceProfile.inferenceMaxLongSide}px upright pipeline ready",
                        style = MaterialTheme.typography.bodySmall,
                        color = AirScrollColors.TextSecondary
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
                            style = MaterialTheme.typography.titleSmall,
                            color = if (debugState.isPinched) AirScrollColors.Cyan else AirScrollColors.TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Pinch ${(debugState.normalizedPinch * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = AirScrollColors.TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (debugState.isPinched) {
                            "Swipe progress: ${(debugState.swipeProgress * 100).toInt().coerceAtMost(100)}%"
                        } else if (lastTriggered != null) {
                            "Last detected: ${lastTriggered!!.label}"
                        } else {
                            "Relaxed or downward hands are ignored automatically."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = AirScrollColors.TextSecondary
                    )
                }
            }
        }
    }
}
