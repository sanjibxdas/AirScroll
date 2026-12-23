package com.airscroll.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airscroll.app.R
import com.airscroll.app.data.GestureSettings
import com.airscroll.app.gesture.GestureAction
import com.airscroll.app.tracking.DeviceOptimizationProfile
import com.airscroll.app.tracking.TrackingStatus
import com.airscroll.app.ui.components.StatusDot
import com.airscroll.app.ui.theme.AirScrollColors
import com.kyant.capsule.ContinuousRoundedRectangle
import com.kyant.shapes.Capsule
import io.github.neoruaa.glasmio.core.IosCardGroupSpacing
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.scaffold.GlasmioPinnedListPage
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonRole
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonSpec
import io.github.neoruaa.glasmio.ui.GlasmioAlertDialog
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioCard
import io.github.neoruaa.glasmio.ui.GlasmioCardTitle
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioGroupedTableFooter
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import io.github.neoruaa.glasmio.ui.GlasmioMenu
import io.github.neoruaa.glasmio.ui.GlasmioMenuItem
import io.github.neoruaa.glasmio.ui.GlasmioMenuSeparator

@Composable
fun HomeScreen(
    listState: LazyListState,
    bottomPadding: Dp,
    isServiceRunning: Boolean,
    status: TrackingStatus,
    statusMessage: String,
    fps: Int,
    delegateName: String,
    totalGesturesFired: Int,
    lastGestureAction: GestureAction?,
    hasCameraPermission: Boolean,
    hasNotificationPermission: Boolean,
    isAccessibilityConnected: Boolean,
    settings: GestureSettings,
    deviceProfile: DeviceOptimizationProfile,
    lastCrashLog: String?,
    onDismissCrashLog: () -> Unit,
    onToggleTracking: () -> Unit,
    onRequestCamera: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onOpenLiveTest: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val glassColors = LocalGlassColors.current
    var menuExpanded by remember { mutableStateOf(false) }
    var showRestrictedDialog by remember { mutableStateOf(false) }
    var showCrashDialog by remember { mutableStateOf(false) }

    val copyCrashLog: () -> Unit = {
        if (!lastCrashLog.isNullOrBlank()) {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("AirScroll Crash Log", lastCrashLog))
            Toast.makeText(context, "Crash log copied", Toast.LENGTH_SHORT).show()
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isServiceRunning) 1.10f else 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    val subtitleText = if (deviceProfile.useLightweightPipeline) {
        deviceProfile.summaryLabel
    } else {
        "Touch-free air gestures · On-device"
    }

    GlasmioPinnedListPage(
        title = "AirScroll",
        subtitle = subtitleText,
        listState = listState,
        bottomPadding = bottomPadding,
        backgroundBrush = AirScrollColors.AmbientGlassBrush,
        verticalArrangement = Arrangement.spacedBy(IosCardGroupSpacing),
        actions = {
            GlasmioMenu(
                expanded = menuExpanded,
                onExpandedChange = { menuExpanded = it },
                itemCount = 4,
                separatorCount = 1,
                anchor = { open ->
                    GlasmioIconButton(onClick = open) {
                        SfIcon("ellipsis", contentDescription = "Quick actions")
                    }
                }
            ) { backdrop, close ->
                GlasmioMenuItem(
                    title = "Live Camera Test",
                    onClick = { close(); onOpenLiveTest() },
                    systemName = "camera.fill",
                    backdrop = backdrop
                )
                GlasmioMenuItem(
                    title = "Tune & Speed",
                    onClick = { close(); onOpenSettings() },
                    systemName = "slider.horizontal.3",
                    backdrop = backdrop
                )
                GlasmioMenuSeparator()
                GlasmioMenuItem(
                    title = "App Info",
                    onClick = { close(); onOpenAppInfo() },
                    systemName = "info.circle",
                    backdrop = backdrop
                )
                GlasmioMenuItem(
                    title = "Accessibility Settings",
                    onClick = { close(); onOpenAccessibility() },
                    systemName = "accessibility",
                    backdrop = backdrop
                )
            }
        }
    ) {
        // Optional crash log card (appears only if a previous crash was recorded locally)
        if (!lastCrashLog.isNullOrBlank()) {
            item(key = "home-crash-log") {
                GlasmioGroupedList {
                    GlasmioListRow(
                        title = "Previous Crash Captured",
                        subtitle = lastCrashLog.lineSequence().take(3).joinToString(" · "),
                        systemName = "exclamationmark.triangle.fill",
                        titleColor = AirScrollColors.Coral,
                        onClick = { showCrashDialog = true },
                        showTopSeparator = false
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlasmioButton(
                            onClick = onDismissCrashLog,
                            modifier = Modifier.weight(1f),
                            size = GlasmioButtonSize.Medium
                        ) {
                            Text("Dismiss")
                        }
                        GlasmioButton(
                            onClick = copyCrashLog,
                            modifier = Modifier.weight(1f),
                            emphasis = GlassEmphasis.Prominent,
                            destructive = true,
                            size = GlasmioButtonSize.Medium
                        ) {
                            SfIcon("doc.on.doc", contentDescription = null, size = 15.dp, tint = Color.White)
                            Text("Copy Log")
                        }
                    }
                }
            }
        }

        // Hero Liquid Glass Control Card
        item(key = "home-hero") {
            GlasmioCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Brand row (uses raster PNG drawable, never adaptive-icon XML)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.airscroll_brand_logo),
                                contentDescription = "AirScroll logo",
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(ContinuousRoundedRectangle(11.dp))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Hand Control",
                                    style = IosTypography.headline,
                                    color = glassColors.content
                                )
                                Text(
                                    text = if (isServiceRunning) "Background service active" else "Tap to start tracking",
                                    style = IosTypography.footnote,
                                    color = glassColors.secondaryContent
                                )
                            }
                        }

                        GlassSurface(
                            shape = Capsule(),
                            emphasis = if (status == TrackingStatus.ACTIVE) GlassEmphasis.Prominent else GlassEmphasis.Regular
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusDot(
                                    color = when {
                                        status == TrackingStatus.ACTIVE -> AirScrollColors.Emerald
                                        status == TrackingStatus.ERROR -> AirScrollColors.Coral
                                        isServiceRunning -> AirScrollColors.Amber
                                        else -> glassColors.secondaryContent
                                    }
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isServiceRunning) "ON" else "OFF",
                                    style = IosTypography.caption1,
                                    fontWeight = FontWeight.Bold,
                                    color = glassColors.content
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Liquid Glass Power Button
                    Box(
                        modifier = Modifier.size(168.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(156.dp)
                                .scale(pulseScale)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = if (isServiceRunning) {
                                            listOf(
                                                AirScrollColors.Cyan.copy(alpha = 0.36f),
                                                AirScrollColors.Violet.copy(alpha = 0.16f),
                                                Color.Transparent
                                            )
                                        } else {
                                            listOf(
                                                AirScrollColors.Violet.copy(alpha = 0.22f),
                                                Color.Transparent
                                            )
                                        }
                                    )
                                )
                        )

                        GlassSurface(
                            modifier = Modifier.size(132.dp),
                            shape = CircleShape,
                            emphasis = if (isServiceRunning) GlassEmphasis.Prominent else GlassEmphasis.Regular,
                            onClick = onToggleTracking
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                SfIcon(
                                    systemName = "power",
                                    contentDescription = if (isServiceRunning) "Stop AirScroll" else "Start AirScroll",
                                    size = 38.dp,
                                    tint = if (isServiceRunning) Color(0xFF041016) else AirScrollColors.Cyan
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (isServiceRunning) "STOP" else "START",
                                    style = IosTypography.caption1,
                                    letterSpacing = 1.6.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isServiceRunning) Color(0xFF041016) else glassColors.content
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = statusMessage,
                        style = IosTypography.subheadline,
                        fontWeight = FontWeight.SemiBold,
                        color = when (status) {
                            TrackingStatus.ACTIVE -> AirScrollColors.Cyan
                            TrackingStatus.ERROR -> AirScrollColors.Coral
                            TrackingStatus.PAUSED_APP_FILTER, TrackingStatus.PAUSED_MANUAL -> AirScrollColors.Amber
                            else -> glassColors.content
                        },
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Telemetry Glass Pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassMetricTile(
                            label = "FPS",
                            value = if (status == TrackingStatus.ACTIVE && fps > 0) "$fps" else "--",
                            modifier = Modifier.weight(1f)
                        )
                        GlassMetricTile(
                            label = "ENGINE",
                            value = delegateName,
                            modifier = Modifier.weight(1f)
                        )
                        GlassMetricTile(
                            label = "SWIPES",
                            value = "$totalGesturesFired",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (lastGestureAction != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Last gesture: ${lastGestureAction.label}",
                            style = IosTypography.footnote,
                            color = glassColors.secondaryContent
                        )
                    }
                }
            }
        }

        // Permissions & Setup Grouped List
        item(key = "home-permissions") {
            Column {
                GlasmioCardTitle("Permissions & Setup")
                GlasmioGroupedList {
                    GlasmioListRow(
                        title = "Camera Access",
                        subtitle = "Required for on-device hand tracking",
                        detail = if (hasCameraPermission) "Allowed" else "Grant",
                        systemName = "camera.fill",
                        onClick = onRequestCamera,
                        showTopSeparator = false
                    )
                    GlasmioListRow(
                        title = "Accessibility Touch",
                        subtitle = "Performs real swipes & taps on screen",
                        detail = if (isAccessibilityConnected) "ON" else "Enable",
                        systemName = "accessibility",
                        onClick = onOpenAccessibility
                    )
                    GlasmioListRow(
                        title = "Notifications",
                        subtitle = "Background Pause/Resume controls",
                        detail = if (hasNotificationPermission) "Allowed" else "Optional",
                        systemName = "bell.fill",
                        onClick = onRequestNotifications
                    )
                    if (!isAccessibilityConnected) {
                        GlasmioListRow(
                            title = "Unlock Restricted Settings",
                            subtitle = "Needed on Android 13–15 for sideloaded APKs",
                            systemName = "checkmark.shield.fill",
                            onClick = { showRestrictedDialog = true }
                        )
                    }
                }
            }
        }

        // Android 13-15 restricted settings quick action card when Accessibility is off
        if (!isAccessibilityConnected) {
            item(key = "home-restricted-cta") {
                GlasmioCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SfIcon(
                                systemName = "exclamationmark.triangle.fill",
                                contentDescription = null,
                                size = 18.dp,
                                tint = AirScrollColors.Amber
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "One-time Accessibility Unlock",
                                style = IosTypography.subheadline,
                                fontWeight = FontWeight.SemiBold,
                                color = AirScrollColors.Amber
                            )
                        }
                        Text(
                            text = "Tap App Info → ⋮ (top right) → Allow restricted settings, then enable AirScroll Touch Control.",
                            style = IosTypography.footnote,
                            color = glassColors.secondaryContent
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlasmioButton(
                                onClick = onOpenAppInfo,
                                modifier = Modifier.weight(1f),
                                size = GlasmioButtonSize.Medium
                            ) {
                                Text("App Info")
                            }
                            GlasmioButton(
                                onClick = onOpenAccessibility,
                                modifier = Modifier.weight(1f),
                                emphasis = GlassEmphasis.Prominent,
                                size = GlasmioButtonSize.Medium
                            ) {
                                Text("Accessibility")
                            }
                        }
                    }
                }
            }
        }

        // Quick jump to Live Camera Test
        item(key = "home-live-test") {
            GlasmioGroupedList {
                GlasmioListRow(
                    title = "Test Hand Tracking Live",
                    subtitle = "Preview upright skeleton, pinch ring & swipe vectors",
                    systemName = "eye.fill",
                    onClick = onOpenLiveTest,
                    showTopSeparator = false
                )
            }
        }

        // Gesture Guide Grouped List
        item(key = "home-gesture-guide") {
            Column {
                GlasmioCardTitle("Air Gesture Guide")
                GlasmioGroupedList {
                    GlasmioListRow(
                        title = "Swipe Up · Next Reel",
                        subtitle = "Touch thumb + index tip into a ring, then lift up",
                        detail = "ON",
                        systemName = "arrow.up",
                        showTopSeparator = false
                    )
                    GlasmioListRow(
                        title = "Swipe Down · Previous Reel",
                        subtitle = "Form the same ring and move hand downward",
                        detail = if (settings.swipeDownEnabled) "ON" else "OFF",
                        systemName = "arrow.down",
                        enabled = settings.swipeDownEnabled
                    )
                    GlasmioListRow(
                        title = "Swipe Left / Right · Stories",
                        subtitle = "Form the ring and slide hand horizontally",
                        detail = if (settings.swipeHorizontalEnabled) "ON" else "OFF",
                        systemName = "arrow.left.and.right",
                        enabled = settings.swipeHorizontalEnabled
                    )
                    GlasmioListRow(
                        title = "Play / Pause · Single Tap",
                        subtitle = "Hold all 4 fingers upright, straight & aligned",
                        detail = if (settings.playPauseEnabled) "ON" else "OFF",
                        systemName = "pause.circle.fill",
                        enabled = settings.playPauseEnabled
                    )
                    GlasmioListRow(
                        title = "Like · Double Tap",
                        subtitle = "Hold upright peace sign straight briefly",
                        detail = if (settings.likeEnabled) "ON" else "OFF",
                        systemName = "heart.fill",
                        enabled = settings.likeEnabled
                    )
                }
                GlasmioGroupedTableFooter(
                    text = if (settings.perAppFilterEnabled) {
                        "Works with either hand · Hidden background mode · Per-app filter active (${settings.allowedPackages.size} apps). Add the AirScroll Quick Settings tile for one-tap control."
                    } else {
                        "Works with either hand · Hidden background mode · Active in all apps. Add the AirScroll Quick Settings tile for one-tap control."
                    }
                )
            }
        }
    }

    // Glasmio Liquid Glass Alert for Android 13-15 restricted settings instructions
    GlasmioAlertDialog(
        visible = showRestrictedDialog,
        onDismissRequest = { showRestrictedDialog = false },
        title = "Unlock Restricted Settings",
        message = "Android disables Accessibility for sideloaded APKs until unlocked:\n\n1. Open App Info → tap ⋮ (top right) → Allow restricted settings.\n2. Open Accessibility → AirScroll Touch Control → turn ON.",
        buttons = listOf(
            GlasmioAlertButtonSpec("App Info", onClick = { showRestrictedDialog = false; onOpenAppInfo() }),
            GlasmioAlertButtonSpec("Accessibility", onClick = { showRestrictedDialog = false; onOpenAccessibility() }),
            GlasmioAlertButtonSpec("Close", onClick = { showRestrictedDialog = false }, role = GlasmioAlertButtonRole.Cancel)
        )
    )

    // Glasmio Liquid Glass Alert for full local crash log inspection
    GlasmioAlertDialog(
        visible = showCrashDialog && !lastCrashLog.isNullOrBlank(),
        onDismissRequest = { showCrashDialog = false },
        title = "Captured Crash Log",
        buttons = listOf(
            GlasmioAlertButtonSpec("Copy Log", onClick = { copyCrashLog(); showCrashDialog = false }),
            GlasmioAlertButtonSpec(
                "Dismiss",
                onClick = { showCrashDialog = false; onDismissCrashLog() },
                role = GlasmioAlertButtonRole.Destructive
            ),
            GlasmioAlertButtonSpec("Close", onClick = { showCrashDialog = false }, role = GlasmioAlertButtonRole.Cancel)
        )
    ) {
        Text(
            text = lastCrashLog.orEmpty(),
            style = IosTypography.caption2.copy(fontFamily = FontFamily.Monospace),
            color = glassColors.secondaryContent,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 220.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 4.dp)
        )
    }
}

@Composable
private fun GlassMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    GlassSurface(
        modifier = modifier,
        shape = ContinuousRoundedRectangle(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = IosTypography.headline,
                color = glassColors.content,
                maxLines = 1
            )
            Text(
                text = label,
                style = IosTypography.caption2,
                color = glassColors.secondaryContent,
                letterSpacing = 1.sp
            )
        }
    }
}
