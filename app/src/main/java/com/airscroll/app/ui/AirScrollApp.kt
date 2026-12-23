package com.airscroll.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.airscroll.app.data.GestureSettings
import com.airscroll.app.data.SettingsRepository
import com.airscroll.app.service.GestureTrackingService
import com.airscroll.app.tracking.DeviceOptimizationProfile
import com.airscroll.app.tracking.RuntimeState
import com.airscroll.app.ui.screens.AppsFilterScreen
import com.airscroll.app.ui.screens.HomeScreen
import com.airscroll.app.ui.screens.SettingsScreen
import com.airscroll.app.ui.screens.TestCameraScreen
import com.airscroll.app.ui.theme.AirScrollColors
import kotlinx.coroutines.launch

enum class AirScrollTab(val label: String, val icon: ImageVector) {
    HOME("Control", Icons.Rounded.Home),
    TEST("Camera", Icons.Rounded.CameraAlt),
    APPS("Apps", Icons.Rounded.Apps),
    SETTINGS("Tune", Icons.Rounded.Tune)
}

@Composable
fun AirScrollApp(
    settingsRepository: SettingsRepository,
    deviceProfile: DeviceOptimizationProfile,
    initialCrashLog: String?,
    onDismissCrashLog: () -> Unit,
    autoStartTrigger: Boolean,
    onAutoStartHandled: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    var currentTab by remember { mutableStateOf(AirScrollTab.HOME) }
    var lastCrashLog by remember { mutableStateOf(initialCrashLog) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasNotificationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val settings by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = GestureSettings())
    val isServiceRunning by RuntimeState.isServiceRunning.collectAsStateWithLifecycle()
    val status by RuntimeState.status.collectAsStateWithLifecycle()
    val statusMessage by RuntimeState.statusMessage.collectAsStateWithLifecycle()
    val fps by RuntimeState.fps.collectAsStateWithLifecycle()
    val delegateName by RuntimeState.delegateName.collectAsStateWithLifecycle()
    val lastGestureAction by RuntimeState.lastGestureAction.collectAsStateWithLifecycle()
    val totalGesturesFired by RuntimeState.totalGesturesFired.collectAsStateWithLifecycle()
    val isAccessibilityConnected by RuntimeState.isAccessibilityConnected.collectAsStateWithLifecycle()

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasCameraPermission = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                hasNotificationPermission = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun startOrStopTracking() {
        if (isServiceRunning) {
            GestureTrackingService.stop(context)
            return
        }
        if (!hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            return
        }
        if (!hasNotificationPermission) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (!isAccessibilityConnected) {
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }
        GestureTrackingService.start(context)
    }

    LaunchedEffect(autoStartTrigger) {
        if (autoStartTrigger) {
            onAutoStartHandled()
            if (hasCameraPermission && isAccessibilityConnected && !isServiceRunning) {
                GestureTrackingService.start(context)
            }
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(AirScrollColors.Background)
            .statusBarsPadding(),
        containerColor = AirScrollColors.Background,
        bottomBar = {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                shape = RoundedCornerShape(24.dp),
                color = AirScrollColors.Surface.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, AirScrollColors.Border)
            ) {
                NavigationBar(
                    containerColor = Color.Transparent,
                    tonalElevation = 0.dp
                ) {
                    AirScrollTab.entries.forEach { tab ->
                        val selected = currentTab == tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = { currentTab = tab },
                            icon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                    modifier = Modifier.size(22.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color(0xFF061018),
                                selectedTextColor = AirScrollColors.Cyan,
                                indicatorColor = AirScrollColors.Cyan,
                                unselectedIconColor = AirScrollColors.TextSecondary,
                                unselectedTextColor = AirScrollColors.TextSecondary
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Crossfade(targetState = currentTab, label = "tabCrossfade") { tab ->
                when (tab) {
                    AirScrollTab.HOME -> HomeScreen(
                        isServiceRunning = isServiceRunning,
                        status = status,
                        statusMessage = statusMessage,
                        fps = fps,
                        delegateName = delegateName,
                        totalGesturesFired = totalGesturesFired,
                        lastGestureAction = lastGestureAction,
                        hasCameraPermission = hasCameraPermission,
                        hasNotificationPermission = hasNotificationPermission,
                        isAccessibilityConnected = isAccessibilityConnected,
                        settings = settings,
                        deviceProfile = deviceProfile,
                        lastCrashLog = lastCrashLog,
                        onDismissCrashLog = {
                            lastCrashLog = null
                            onDismissCrashLog()
                        },
                        onToggleTracking = ::startOrStopTracking,
                        onRequestCamera = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                        onRequestNotifications = {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        },
                        onOpenAccessibility = {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        },
                        onOpenAppInfo = {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            }
                            context.startActivity(intent)
                        },
                        onOpenLiveTest = { currentTab = AirScrollTab.TEST }
                    )

                    AirScrollTab.TEST -> TestCameraScreen(
                        settings = settings,
                        deviceProfile = deviceProfile,
                        hasCameraPermission = hasCameraPermission,
                        onRequestCamera = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                        onToggleCameraFacing = {
                            scope.launch {
                                settingsRepository.update { it.copy(useFrontCamera = !it.useFrontCamera) }
                            }
                        }
                    )

                    AirScrollTab.APPS -> AppsFilterScreen(
                        settings = settings,
                        onToggleFilterEnabled = { enabled ->
                            scope.launch {
                                settingsRepository.update { it.copy(perAppFilterEnabled = enabled) }
                            }
                        },
                        onTogglePackage = { pkg ->
                            scope.launch { settingsRepository.togglePackage(pkg) }
                        },
                        onSelectAllPresets = {
                            scope.launch {
                                settingsRepository.update {
                                    it.copy(allowedPackages = GestureSettings.DEFAULT_ALLOWED_PACKAGES)
                                }
                            }
                        }
                    )

                    AirScrollTab.SETTINGS -> SettingsScreen(
                        settings = settings,
                        deviceProfile = deviceProfile,
                        onUpdate = { transform ->
                            scope.launch { settingsRepository.update(transform) }
                        },
                        onResetDefaults = {
                            scope.launch { settingsRepository.resetDefaults() }
                        }
                    )
                }
            }
        }
    }
}
