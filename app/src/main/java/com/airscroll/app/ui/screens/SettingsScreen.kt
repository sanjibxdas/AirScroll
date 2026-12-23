package com.airscroll.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.airscroll.app.BuildConfig
import com.airscroll.app.data.GestureSettings
import com.airscroll.app.tracking.DeviceOptimizationProfile
import com.airscroll.app.tracking.EngineMode
import com.airscroll.app.ui.components.NeonCard
import com.airscroll.app.ui.components.SectionHeader
import com.airscroll.app.ui.theme.AirScrollColors
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: GestureSettings,
    deviceProfile: DeviceOptimizationProfile,
    onUpdate: ((GestureSettings) -> GestureSettings) -> Unit,
    onResetDefaults: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = AirScrollColors.Cyan,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Tune & Settings",
                        style = MaterialTheme.typography.headlineSmall,
                        color = AirScrollColors.TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Dial in ring sensitivity, swipe speed, and active gestures",
                        style = MaterialTheme.typography.bodySmall,
                        color = AirScrollColors.TextSecondary
                    )
                }
            }
        }

        // Camera lens selector
        item {
            NeonCard {
                SectionHeader(
                    title = "Camera Lens",
                    subtitle = "Front camera is recommended while watching Reels or Shorts"
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LensChip(
                        label = "Front Camera",
                        selected = settings.useFrontCamera,
                        onClick = { onUpdate { it.copy(useFrontCamera = true) } },
                        modifier = Modifier.weight(1f)
                    )
                    LensChip(
                        label = "Rear Camera",
                        selected = !settings.useFrontCamera,
                        onClick = { onUpdate { it.copy(useFrontCamera = false) } },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Android Go / Unisoc Performance controls
        item {
            NeonCard {
                SectionHeader(
                    title = "Performance Engine",
                    subtitle = "Auto selects ${deviceProfile.recommendedDelegateLabel} (${deviceProfile.summaryLabel}) to avoid GPU driver crashes"
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EngineMode.entries.forEach { mode ->
                        LensChip(
                            label = if (mode == EngineMode.AUTO) "Auto (${deviceProfile.recommendedDelegateLabel})" else mode.label,
                            selected = settings.engineMode == mode,
                            onClick = { onUpdate { it.copy(engineMode = mode) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Frame Rate Cap",
                    style = MaterialTheme.typography.bodySmall,
                    color = AirScrollColors.TextSecondary,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Auto (${deviceProfile.recommendedFpsCap})", 15 to "15 FPS", 20 to "20 FPS", 30 to "30 FPS")
                        .forEach { (cap, label) ->
                            LensChip(
                                label = label,
                                selected = settings.fpsCap == cap,
                                onClick = { onUpdate { it.copy(fpsCap = cap) } },
                                modifier = Modifier.weight(1f)
                            )
                        }
                }
            }
        }

        // Calibration sliders
        item {
            NeonCard {
                SectionHeader(
                    title = "Gesture Calibration",
                    subtitle = "Test live in the Camera tab to feel your sweet spot"
                )
                Spacer(modifier = Modifier.height(14.dp))

                SettingSlider(
                    title = "Pinch Ring Sensitivity",
                    subtitle = "Higher = fingertips trigger the ring from slightly further apart",
                    valueLabel = "${(settings.pinchThreshold * 100).roundToInt()}%",
                    value = settings.pinchThreshold,
                    valueRange = 0.25f..0.55f,
                    onValueChange = { v -> onUpdate { it.copy(pinchThreshold = v) } }
                )

                HorizontalDivider(color = AirScrollColors.Border, modifier = Modifier.padding(vertical = 10.dp))

                SettingSlider(
                    title = "Swipe Distance Threshold",
                    subtitle = "Lower = flick gently · Higher = deliberate hand motion",
                    valueLabel = "${(settings.swipeDistance * 100).roundToInt()}%",
                    value = settings.swipeDistance,
                    valueRange = 0.05f..0.20f,
                    onValueChange = { v -> onUpdate { it.copy(swipeDistance = v) } }
                )

                HorizontalDivider(color = AirScrollColors.Border, modifier = Modifier.padding(vertical = 10.dp))

                SettingSlider(
                    title = "Touch Swipe Duration",
                    subtitle = "Speed of the simulated finger swipe on your display",
                    valueLabel = "${settings.swipeDurationMs} ms",
                    value = settings.swipeDurationMs.toFloat(),
                    valueRange = 140f..400f,
                    onValueChange = { v -> onUpdate { it.copy(swipeDurationMs = (v / 10f).roundToInt() * 10L) } }
                )

                HorizontalDivider(color = AirScrollColors.Border, modifier = Modifier.padding(vertical = 10.dp))

                SettingSlider(
                    title = "Cooldown Between Gestures",
                    subtitle = "Prevents one swipe from accidentally skipping two reels",
                    valueLabel = "${settings.cooldownMs} ms",
                    value = settings.cooldownMs.toFloat(),
                    valueRange = 300f..1800f,
                    onValueChange = { v -> onUpdate { it.copy(cooldownMs = (v / 50f).roundToInt() * 50L) } }
                )
            }
        }

        // Enabled Gestures
        item {
            NeonCard {
                SectionHeader(
                    title = "Active Gestures",
                    subtitle = "Swipe Up (next reel) is always enabled"
                )
                Spacer(modifier = Modifier.height(10.dp))

                ToggleRow(
                    title = "Swipe Down (Previous Reel)",
                    subtitle = "Ring + move hand downward",
                    checked = settings.swipeDownEnabled,
                    onCheckedChange = { c -> onUpdate { it.copy(swipeDownEnabled = c) } }
                )
                ToggleRow(
                    title = "Swipe Left / Right (Stories)",
                    subtitle = "Ring + move hand horizontally",
                    checked = settings.swipeHorizontalEnabled,
                    onCheckedChange = { c -> onUpdate { it.copy(swipeHorizontalEnabled = c) } }
                )
                ToggleRow(
                    title = "Play / Pause (Single Tap)",
                    subtitle = "Hold an open palm steady briefly",
                    checked = settings.playPauseEnabled,
                    onCheckedChange = { c -> onUpdate { it.copy(playPauseEnabled = c) } }
                )
                ToggleRow(
                    title = "Like (Double Tap)",
                    subtitle = "Hold a peace sign (✌️) briefly",
                    checked = settings.likeEnabled,
                    onCheckedChange = { c -> onUpdate { it.copy(likeEnabled = c) } }
                )
            }
        }

        // Feedback
        item {
            NeonCard {
                SectionHeader(
                    title = "Feedback",
                    subtitle = "Zero floating overlay — discreet confirmation only"
                )
                Spacer(modifier = Modifier.height(10.dp))
                ToggleRow(
                    title = "Haptic Vibration Pulse",
                    subtitle = "Subtle buzz when a gesture fires",
                    checked = settings.hapticFeedback,
                    onCheckedChange = { c -> onUpdate { it.copy(hapticFeedback = c) } }
                )
                ToggleRow(
                    title = "Notification Action Flash",
                    subtitle = "Briefly update notification text with last gesture",
                    checked = settings.visualPulseFeedback,
                    onCheckedChange = { c -> onUpdate { it.copy(visualPulseFeedback = c) } }
                )
            }
        }

        // Reset + About
        item {
            OutlinedButton(
                onClick = onResetDefaults,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, AirScrollColors.Border),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AirScrollColors.TextPrimary)
            ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Reset Defaults")
            }
        }

        item {
            NeonCard(backgroundColor = AirScrollColors.SurfaceElevated) {
                Text(
                    text = "AirScroll v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.titleSmall,
                    color = AirScrollColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "100% private & offline. Hand tracking runs locally using MediaPipe Hand Landmarker — no video or images are ever saved or uploaded.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AirScrollColors.TextSecondary
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun LensChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) AirScrollColors.CyanSoft else AirScrollColors.SurfaceElevated,
        border = BorderStroke(
            1.dp,
            if (selected) AirScrollColors.Cyan else AirScrollColors.Border
        )
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 10.dp),
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) AirScrollColors.Cyan else AirScrollColors.TextSecondary,
            fontWeight = FontWeight.SemiBold,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
private fun SettingSlider(
    title: String,
    subtitle: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = AirScrollColors.TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelLarge,
                color = AirScrollColors.Cyan,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = AirScrollColors.TextSecondary
        )
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = AirScrollColors.Cyan,
                activeTrackColor = AirScrollColors.Cyan,
                inactiveTrackColor = AirScrollColors.SurfaceElevated
            )
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = AirScrollColors.TextPrimary,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = AirScrollColors.TextSecondary
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF061018),
                checkedTrackColor = AirScrollColors.Cyan,
                uncheckedThumbColor = AirScrollColors.TextSecondary,
                uncheckedTrackColor = AirScrollColors.SurfaceElevated
            )
        )
    }
}
