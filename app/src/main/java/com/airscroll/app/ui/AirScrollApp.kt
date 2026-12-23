package com.airscroll.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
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
import com.airscroll.app.ui.components.AmbientBackdrop
import com.airscroll.app.ui.screens.AppsFilterScreen
import com.airscroll.app.ui.screens.HomeScreen
import com.airscroll.app.ui.screens.SettingsScreen
import com.airscroll.app.ui.screens.TestCameraScreen
import com.airscroll.app.ui.theme.AirScrollTheme
import io.github.neoruaa.glasmio.core.IosPageHorizontalPadding
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.glass.LocalBlurBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.scaffold.glasmioNavigationBarBottomMargin
import io.github.neoruaa.glasmio.scaffold.glasmioNavigationScrollHint
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioNavigationScrollState
import io.github.neoruaa.glasmio.ui.CompactBottomControlSize
import io.github.neoruaa.glasmio.ui.GlasmioNavigationBar
import io.github.neoruaa.glasmio.ui.GlasmioNavigationBarStyle
import io.github.neoruaa.glasmio.ui.GlasmioTabItem
import kotlinx.coroutines.launch

enum class AirScrollTab(
    val label: String,
    val symbol: SfSymbol,
    val selectedSymbol: SfSymbol
) {
    HOME("Control", SfSymbol.House, SfSymbol.HouseFilled),
    TEST("Camera", SfSymbol.Sparkles, SfSymbol.Sparkles),
    APPS("Apps", SfSymbol.SquareStack, SfSymbol.SquareStackFilled),
    SETTINGS("Tune", SfSymbol.Gearshape, SfSymbol.Gearshape)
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

    AirScrollTheme(
        liquidGlassEnabled = settings.liquidGlassEnabled,
        reduceTransparency = settings.reduceTransparency
    ) {
        GlasmioBackdropHost(
            modifier = Modifier.fillMaxSize(),
            sampledContent = { AmbientBackdrop() },
            overlayContent = { _ ->
                val navBackdrop = rememberLayerBackdrop()
                val homeListState = rememberLazyListState()
                val appsListState = rememberLazyListState()
                val settingsListState = rememberLazyListState()

                val activeScrollState = when (currentTab) {
                    AirScrollTab.HOME -> homeListState
                    AirScrollTab.TEST -> null
                    AirScrollTab.APPS -> appsListState
                    AirScrollTab.SETTINGS -> settingsListState
                }
                val navigationScrollState = rememberGlasmioNavigationScrollState(
                    scrollState = activeScrollState,
                    enabled = activeScrollState != null
                )

                LaunchedEffect(currentTab) {
                    navigationScrollState.expand()
                }

                val bottomBarStyle = GlasmioNavigationBarStyle.Portrait
                val bottomBarInsets = WindowInsets.navigationBars
                    .union(WindowInsets.displayCutout.only(WindowInsetsSides.Bottom))
                val bottomBarMargin = glasmioNavigationBarBottomMargin(bottomBarInsets)
                val bottomContentPadding = bottomBarInsets.asPaddingValues().calculateBottomPadding() +
                    bottomBarStyle.surfaceHeight + bottomBarMargin + 12.dp

                val tabItems = remember(currentTab) {
                    AirScrollTab.entries.map { tab ->
                        GlasmioTabItem(
                            key = tab,
                            label = tab.label,
                            symbol = if (currentTab == tab) tab.selectedSymbol else tab.symbol
                        )
                    }
                }

                val openAppInfo: () -> Unit = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    context.startActivity(intent)
                }
                val openAccessibility: () -> Unit = {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    // Page host recorded into navBackdrop so the floating glass bottom bar
                    // and modal windows (GlasmioMenu / GlasmioAlertDialog) sample live content
                    // without feeding back into themselves.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .layerBackdrop(navBackdrop)
                            .nestedScroll(navigationScrollState.nestedScrollConnection)
                    ) {
                        CompositionLocalProvider(LocalBlurBackdrop provides navBackdrop) {
                            Crossfade(targetState = currentTab, label = "tabCrossfade") { tab ->
                                when (tab) {
                                    AirScrollTab.HOME -> HomeScreen(
                                        listState = homeListState,
                                        bottomPadding = bottomContentPadding,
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
                                        onOpenAccessibility = openAccessibility,
                                        onOpenAppInfo = openAppInfo,
                                        onOpenLiveTest = { currentTab = AirScrollTab.TEST },
                                        onOpenSettings = { currentTab = AirScrollTab.SETTINGS }
                                    )

                                    AirScrollTab.TEST -> TestCameraScreen(
                                        settings = settings,
                                        deviceProfile = deviceProfile,
                                        hasCameraPermission = hasCameraPermission,
                                        bottomPadding = bottomContentPadding,
                                        onRequestCamera = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                                        onToggleCameraFacing = {
                                            scope.launch {
                                                settingsRepository.update { it.copy(useFrontCamera = !it.useFrontCamera) }
                                            }
                                        },
                                        onUpdateEngineMode = { mode ->
                                            scope.launch {
                                                settingsRepository.update { it.copy(engineMode = mode) }
                                            }
                                        }
                                    )

                                    AirScrollTab.APPS -> AppsFilterScreen(
                                        listState = appsListState,
                                        bottomPadding = bottomContentPadding,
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
                                        listState = settingsListState,
                                        bottomPadding = bottomContentPadding,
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

                    // Floating Glasmio Liquid Glass navigation bar outside navBackdrop
                    GlasmioNavigationBar(
                        items = tabItems,
                        selectedKey = currentTab,
                        onSelected = { currentTab = it },
                        onReselect = { tab ->
                            scope.launch {
                                when (tab) {
                                    AirScrollTab.HOME -> homeListState.animateScrollToItem(0)
                                    AirScrollTab.APPS -> appsListState.animateScrollToItem(0)
                                    AirScrollTab.SETTINGS -> settingsListState.animateScrollToItem(0)
                                    AirScrollTab.TEST -> Unit
                                }
                            }
                        },
                        onExpand = { navigationScrollState.expand() },
                        compactProgress = navigationScrollState.compactProgress,
                        compactSize = CompactBottomControlSize,
                        backdrop = navBackdrop,
                        style = bottomBarStyle,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = IosPageHorizontalPadding)
                            .padding(bottom = bottomBarMargin)
                            .glasmioNavigationScrollHint(navigationScrollState.scrollHintProgress)
                            .windowInsetsPadding(bottomBarInsets)
                    )
                }
            }
        )
    }
}
