package com.airscroll.app.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airscroll.app.R
import com.airscroll.app.data.GestureSettings
import com.airscroll.app.gesture.GestureAction
import com.airscroll.app.tracking.DeviceOptimizationProfile
import com.airscroll.app.tracking.TrackingStatus
import com.airscroll.app.ui.components.NeonCard
import com.airscroll.app.ui.components.SectionHeader
import com.airscroll.app.ui.components.StatusChip
import com.airscroll.app.ui.components.StatusDot
import com.airscroll.app.ui.theme.AirScrollColors

@Composable
fun HomeScreen(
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
    onOpenLiveTest: () -> Unit
) {
    val context = LocalContext.current
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isServiceRunning) 1.09f else 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Optional crash log card (only appears if a previous crash was captured locally)
        if (!lastCrashLog.isNullOrBlank()) {
            item {
                NeonCard(
                    borderColor = AirScrollColors.Coral.copy(alpha = 0.6f),
                    backgroundColor = AirScrollColors.Coral.copy(alpha = 0.08f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.BugReport,
                            contentDescription = null,
                            tint = AirScrollColors.Coral,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Previous Crash Captured",
                            style = MaterialTheme.typography.titleSmall,
                            color = AirScrollColors.Coral,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = lastCrashLog.lineSequence().take(6).joinToString("\n"),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = AirScrollColors.TextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onDismissCrashLog,
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, AirScrollColors.Border)
                        ) {
                            Text("Dismiss", color = AirScrollColors.TextSecondary)
                        }
                        Button(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("AirScroll Crash Log", lastCrashLog))
                                Toast.makeText(context, "Crash log copied", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AirScrollColors.Coral,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy Log")
                        }
                    }
                }
            }
        }

        // Header bar (uses raster PNG drawable, never adaptive-icon XML, to prevent Compose crash)
        item {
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
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "AirScroll",
                            style = MaterialTheme.typography.headlineSmall,
                            color = AirScrollColors.TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (deviceProfile.useLightweightPipeline) {
                                deviceProfile.summaryLabel
                            } else {
                                "Touch-free air gestures · On-device"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = AirScrollColors.TextSecondary
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = AirScrollColors.SurfaceElevated,
                    border = BorderStroke(1.dp, AirScrollColors.Border)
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
                                else -> AirScrollColors.TextMuted
                            }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isServiceRunning) "ON" else "OFF",
                            style = MaterialTheme.typography.labelSmall,
                            color = AirScrollColors.TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Big glowing power button hero
        item {
            NeonCard(
                borderColor = if (isServiceRunning) AirScrollColors.Cyan.copy(alpha = 0.55f) else AirScrollColors.Border,
                backgroundColor = AirScrollColors.Surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.size(176.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        // Outer glow halo
                        Box(
                            modifier = Modifier
                                .size(164.dp)
                                .scale(pulseScale)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = if (isServiceRunning) {
                                            listOf(
                                                AirScrollColors.Cyan.copy(alpha = 0.30f),
                                                AirScrollColors.Violet.copy(alpha = 0.14f),
                                                Color.Transparent
                                            )
                                        } else {
                                            listOf(
                                                AirScrollColors.Violet.copy(alpha = 0.18f),
                                                Color.Transparent
                                            )
                                        }
                                    )
                                )
                        )

                        // Interactive ring button
                        Box(
                            modifier = Modifier
                                .size(134.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isServiceRunning) {
                                        Brush.linearGradient(
                                            colors = listOf(AirScrollColors.Cyan, AirScrollColors.Violet)
                                        )
                                    } else {
                                        Brush.linearGradient(
                                            colors = listOf(
                                                AirScrollColors.SurfaceElevated,
                                                Color(0xFF1A2233)
                                            )
                                        )
                                    }
                                )
                                .border(
                                    width = 2.dp,
                                    brush = AirScrollColors.NeonBrush,
                                    shape = CircleShape
                                )
                                .clickable(onClick = onToggleTracking),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Rounded.PowerSettingsNew,
                                    contentDescription = if (isServiceRunning) "Stop AirScroll" else "Start AirScroll",
                                    tint = if (isServiceRunning) Color(0xFF061018) else AirScrollColors.Cyan,
                                    modifier = Modifier.size(40.dp)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (isServiceRunning) "STOP" else "START",
                                    fontSize = 13.sp,
                                    letterSpacing = 1.6.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isServiceRunning) Color(0xFF061018) else AirScrollColors.TextPrimary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.titleSmall,
                        color = when (status) {
                            TrackingStatus.ACTIVE -> AirScrollColors.Cyan
                            TrackingStatus.ERROR -> AirScrollColors.Coral
                            TrackingStatus.PAUSED_APP_FILTER, TrackingStatus.PAUSED_MANUAL -> AirScrollColors.Amber
                            else -> AirScrollColors.TextPrimary
                        },
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Telemetry strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricBox(
                            label = "FPS",
                            value = if (status == TrackingStatus.ACTIVE && fps > 0) "$fps" else "--",
                            modifier = Modifier.weight(1f)
                        )
                        MetricBox(
                            label = "ENGINE",
                            value = delegateName,
                            modifier = Modifier.weight(1f)
                        )
                        MetricBox(
                            label = "SWIPES",
                            value = "$totalGesturesFired",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (lastGestureAction != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Last gesture: ${lastGestureAction.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = AirScrollColors.TextSecondary
                        )
                    }
                }
            }
        }

        // Permissions strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusChip(
                    icon = Icons.Rounded.CameraAlt,
                    label = if (hasCameraPermission) "Camera OK" else "Camera",
                    isOk = hasCameraPermission,
                    onClick = onRequestCamera,
                    modifier = Modifier.weight(1f)
                )
                StatusChip(
                    icon = Icons.Rounded.AccessibilityNew,
                    label = if (isAccessibilityConnected) "Touch OK" else "Access.",
                    isOk = isAccessibilityConnected,
                    onClick = onOpenAccessibility,
                    modifier = Modifier.weight(1f)
                )
                StatusChip(
                    icon = Icons.Rounded.Notifications,
                    label = if (hasNotificationPermission) "Notif OK" else "Alerts",
                    isOk = hasNotificationPermission,
                    onClick = onRequestNotifications,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Android 13-15 restricted settings helper card when Accessibility is off
        if (!isAccessibilityConnected) {
            item {
                NeonCard(
                    borderColor = AirScrollColors.Amber.copy(alpha = 0.45f),
                    backgroundColor = AirScrollColors.Amber.copy(alpha = 0.07f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = AirScrollColors.Amber,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Enable Accessibility (Android 13–15)",
                            style = MaterialTheme.typography.titleSmall,
                            color = AirScrollColors.Amber,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Because APKs installed from GitHub are sideloaded, Android disables Accessibility until unlocked:\n" +
                            "1. Tap App Info → ⋮ (top right) → Allow restricted settings\n" +
                            "2. Tap Accessibility → AirScroll Touch Control → Turn ON",
                        style = MaterialTheme.typography.bodySmall,
                        color = AirScrollColors.TextSecondary,
                        lineHeight = 18.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onOpenAppInfo,
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, AirScrollColors.Amber.copy(alpha = 0.5f))
                        ) {
                            Text("App Info", color = AirScrollColors.Amber)
                        }
                        Button(
                            onClick = onOpenAccessibility,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AirScrollColors.Amber,
                                contentColor = Color(0xFF0A0D12)
                            )
                        ) {
                            Text("Accessibility", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Quick tip for Live Camera Test & hidden mode
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = AirScrollColors.CyanSoft,
                border = BorderStroke(1.dp, AirScrollColors.Cyan.copy(alpha = 0.3f)),
                onClick = onOpenLiveTest
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Test Your Hand Tracking Live",
                            style = MaterialTheme.typography.labelLarge,
                            color = AirScrollColors.Cyan,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Preview finger skeleton, pinch ring & swipe vectors before scrolling.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AirScrollColors.TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Open →",
                        style = MaterialTheme.typography.labelLarge,
                        color = AirScrollColors.Cyan,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Gesture Cheat Sheet
        item {
            SectionHeader(
                title = "Air Gesture Guide",
                subtitle = "Works with either your left or right hand · Hidden background mode"
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GestureGuideRow(
                    icon = Icons.Rounded.ArrowUpward,
                    title = "Swipe Up · Next Reel",
                    description = "Touch thumb + index tip into a ring, then lift hand upward",
                    enabled = true,
                    accent = AirScrollColors.Cyan
                )
                GestureGuideRow(
                    icon = Icons.Rounded.ArrowDownward,
                    title = "Swipe Down · Previous Reel",
                    description = "Form the same ring and move hand downward",
                    enabled = settings.swipeDownEnabled,
                    accent = AirScrollColors.Cyan
                )
                GestureGuideRow(
                    icon = Icons.Rounded.SwapHoriz,
                    title = "Swipe Left / Right · Stories",
                    description = "Form the ring and slide hand left or right",
                    enabled = settings.swipeHorizontalEnabled,
                    accent = AirScrollColors.Violet
                )
                GestureGuideRow(
                    icon = Icons.Rounded.PauseCircle,
                    title = "Play / Pause · Single Tap",
                    description = "Hold all 4 fingers upright, straight & aligned (relaxed hands ignored)",
                    enabled = settings.playPauseEnabled,
                    accent = AirScrollColors.Emerald
                )
                GestureGuideRow(
                    icon = Icons.Rounded.Favorite,
                    title = "Like · Double Tap",
                    description = "Hold upright peace sign (✌️) straight briefly",
                    enabled = settings.likeEnabled,
                    accent = Color(0xFFF43F5E)
                )
            }
        }

        // Quick Settings tile tip
        item {
            NeonCard(backgroundColor = AirScrollColors.SurfaceElevated) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.PanTool,
                        contentDescription = null,
                        tint = AirScrollColors.Violet,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (settings.perAppFilterEnabled) {
                            "Per-app filter active (${settings.allowedPackages.size} apps). Pull down Quick Settings to add the AirScroll tile."
                        } else {
                            "Tracking active in all apps. Add the AirScroll Quick Settings tile for one-tap control."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = AirScrollColors.TextSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun MetricBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = AirScrollColors.SurfaceElevated,
        border = BorderStroke(1.dp, AirScrollColors.Border)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = AirScrollColors.TextPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = AirScrollColors.TextMuted,
                letterSpacing = 1.sp
            )
        }
    }
}

@Composable
private fun GestureGuideRow(
    icon: ImageVector,
    title: String,
    description: String,
    enabled: Boolean,
    accent: Color
) {
    val tint = if (enabled) accent else AirScrollColors.TextMuted
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = AirScrollColors.Surface,
        border = BorderStroke(1.dp, if (enabled) AirScrollColors.Border else Color(0xFF161C27))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (enabled) AirScrollColors.TextPrimary else AirScrollColors.TextMuted,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = AirScrollColors.TextSecondary
                )
            }
            if (!enabled) {
                Text(
                    text = "OFF",
                    style = MaterialTheme.typography.labelSmall,
                    color = AirScrollColors.TextMuted
                )
            }
        }
    }
}
