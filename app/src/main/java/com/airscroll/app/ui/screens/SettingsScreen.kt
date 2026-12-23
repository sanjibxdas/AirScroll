package com.airscroll.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.airscroll.app.BuildConfig
import com.airscroll.app.data.GestureSettings
import com.airscroll.app.tracking.DeviceOptimizationProfile
import com.airscroll.app.tracking.EngineMode
import com.airscroll.app.ui.theme.AirScrollColors
import io.github.neoruaa.glasmio.core.IosCardGroupSpacing
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.preference.GlasmioSwitchPreference
import io.github.neoruaa.glasmio.scaffold.GlasmioPinnedListPage
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonRole
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonSpec
import io.github.neoruaa.glasmio.ui.GlasmioAlertDialog
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioCardTitle
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioGroupedTableFooter
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import io.github.neoruaa.glasmio.ui.GlasmioSegmentedControl
import io.github.neoruaa.glasmio.ui.GlasmioSlider
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    listState: LazyListState,
    bottomPadding: Dp,
    settings: GestureSettings,
    deviceProfile: DeviceOptimizationProfile,
    onUpdate: ((GestureSettings) -> GestureSettings) -> Unit,
    onResetDefaults: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    var showResetConfirm by remember { mutableStateOf(false) }

    val lensItems = remember { listOf(true to "Front", false to "Rear") }
    val engineItems = remember(deviceProfile.recommendedDelegateLabel) {
        EngineMode.entries.map { mode ->
            mode to if (mode == EngineMode.AUTO) "Auto (${deviceProfile.recommendedDelegateLabel})" else mode.label
        }
    }
    val fpsCapItems = remember {
        listOf(0 to "Auto", 15 to "15 FPS", 20 to "20 FPS", 30 to "30 FPS")
    }

    GlasmioPinnedListPage(
        title = "Tune",
        subtitle = "Sensitivity, speed & Liquid Glass",
        listState = listState,
        bottomPadding = bottomPadding,
        backgroundBrush = AirScrollColors.AmbientGlassBrush,
        verticalArrangement = Arrangement.spacedBy(IosCardGroupSpacing)
    ) {
        // Camera & Engine Controls
        item(key = "settings-camera-engine") {
            Column {
                GlasmioCardTitle("Camera & Engine")
                GlasmioGroupedList {
                    GlasmioListRow(
                        title = "Camera Lens",
                        subtitle = "Front camera recommended for Reels & Shorts",
                        systemName = "camera.fill",
                        showTopSeparator = false,
                        adjustment = {
                            GlasmioSegmentedControl(
                                items = lensItems,
                                selected = settings.useFrontCamera,
                                onSelected = { front -> onUpdate { it.copy(useFrontCamera = front) } },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    )
                    GlasmioListRow(
                        title = "Performance Engine",
                        subtitle = "Auto selects ${deviceProfile.recommendedDelegateLabel} (${deviceProfile.summaryLabel})",
                        systemName = "sparkles",
                        adjustment = {
                            GlasmioSegmentedControl(
                                items = engineItems,
                                selected = settings.engineMode,
                                onSelected = { mode -> onUpdate { it.copy(engineMode = mode) } },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    )
                    GlasmioListRow(
                        title = "Frame Rate Cap",
                        subtitle = "Auto runs uncapped at your device's smoothest speed",
                        systemName = "slider.horizontal.3",
                        adjustment = {
                            GlasmioSegmentedControl(
                                items = fpsCapItems,
                                selected = settings.fpsCap,
                                onSelected = { cap -> onUpdate { it.copy(fpsCap = cap) } },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    )
                }
            }
        }

        // Calibration Glasmio Sliders
        item(key = "settings-calibration") {
            Column {
                GlasmioCardTitle("Gesture Calibration")
                GlasmioGroupedList {
                    GlasmioListRow(
                        title = "Pinch Ring Sensitivity",
                        subtitle = "Higher triggers the ring from slightly further apart",
                        showTopSeparator = false,
                        adjustment = {
                            SliderWithValue(
                                valueLabel = "${(settings.pinchThreshold * 100).roundToInt()}%",
                                value = settings.pinchThreshold.coerceIn(0.25f, 0.55f),
                                valueRange = 0.25f..0.55f,
                                onValueChange = { v -> onUpdate { it.copy(pinchThreshold = v) } }
                            )
                        }
                    )
                    GlasmioListRow(
                        title = "Swipe Distance Threshold",
                        subtitle = "Lower flicks gently · Higher needs deliberate movement",
                        adjustment = {
                            SliderWithValue(
                                valueLabel = "${(settings.swipeDistance * 100).roundToInt()}%",
                                value = settings.swipeDistance.coerceIn(0.04f, 0.18f),
                                valueRange = 0.04f..0.18f,
                                onValueChange = { v -> onUpdate { it.copy(swipeDistance = v) } }
                            )
                        }
                    )
                    GlasmioListRow(
                        title = "Touch Swipe Duration",
                        subtitle = "Lower gives a faster, snappier reel fling",
                        adjustment = {
                            SliderWithValue(
                                valueLabel = "${settings.swipeDurationMs} ms",
                                value = settings.swipeDurationMs.toFloat().coerceIn(80f, 320f),
                                valueRange = 80f..320f,
                                onValueChange = { v -> onUpdate { it.copy(swipeDurationMs = (v / 5f).roundToInt() * 5L) } }
                            )
                        }
                    )
                    GlasmioListRow(
                        title = "Cooldown Between Gestures",
                        subtitle = "Prevents one swipe from skipping two reels",
                        adjustment = {
                            SliderWithValue(
                                valueLabel = "${settings.cooldownMs} ms",
                                value = settings.cooldownMs.toFloat().coerceIn(200f, 1400f),
                                valueRange = 200f..1400f,
                                onValueChange = { v -> onUpdate { it.copy(cooldownMs = (v / 20f).roundToInt() * 20L) } }
                            )
                        }
                    )
                }
            }
        }

        // Enabled Gestures
        item(key = "settings-gestures") {
            Column {
                GlasmioCardTitle("Active Gestures")
                GlasmioGroupedList {
                    GlasmioSwitchPreference(
                        title = { Text("Swipe Down (Previous Reel)", color = glassColors.content) },
                        description = "Ring + move hand downward",
                        icon = { SfIcon("arrow.down", contentDescription = null, tint = AirScrollColors.Cyan) },
                        checked = settings.swipeDownEnabled,
                        onCheckedChange = { c -> onUpdate { it.copy(swipeDownEnabled = c) } },
                        rowClickable = true,
                        showTopSeparator = false
                    )
                    GlasmioSwitchPreference(
                        title = { Text("Swipe Left / Right (Stories)", color = glassColors.content) },
                        description = "Ring + move hand horizontally",
                        icon = { SfIcon("arrow.left.and.right", contentDescription = null, tint = AirScrollColors.Violet) },
                        checked = settings.swipeHorizontalEnabled,
                        onCheckedChange = { c -> onUpdate { it.copy(swipeHorizontalEnabled = c) } },
                        rowClickable = true
                    )
                    GlasmioSwitchPreference(
                        title = { Text("Play / Pause (Single Tap)", color = glassColors.content) },
                        description = "Hold all 4 fingers upright, straight & aligned",
                        icon = { SfIcon("pause.circle.fill", contentDescription = null, tint = AirScrollColors.Emerald) },
                        checked = settings.playPauseEnabled,
                        onCheckedChange = { c -> onUpdate { it.copy(playPauseEnabled = c) } },
                        rowClickable = true
                    )
                    GlasmioSwitchPreference(
                        title = { Text("Like (Double Tap)", color = glassColors.content) },
                        description = "Hold upright peace sign straight briefly",
                        icon = { SfIcon("heart.fill", contentDescription = null, tint = AirScrollColors.Rose) },
                        checked = settings.likeEnabled,
                        onCheckedChange = { c -> onUpdate { it.copy(likeEnabled = c) } },
                        rowClickable = true
                    )
                }
                GlasmioGroupedTableFooter("Swipe Up (next reel) is always enabled.")
            }
        }

        // Feedback & Liquid Glass Appearance
        item(key = "settings-feedback-glass") {
            Column {
                GlasmioCardTitle("Feedback & Liquid Glass")
                GlasmioGroupedList {
                    GlasmioSwitchPreference(
                        title = { Text("Haptic Vibration Pulse", color = glassColors.content) },
                        description = "Subtle buzz when a gesture fires",
                        checked = settings.hapticFeedback,
                        onCheckedChange = { c -> onUpdate { it.copy(hapticFeedback = c) } },
                        rowClickable = true,
                        showTopSeparator = false
                    )
                    GlasmioSwitchPreference(
                        title = { Text("Notification Action Flash", color = glassColors.content) },
                        description = "Briefly update notification text with last gesture",
                        checked = settings.visualPulseFeedback,
                        onCheckedChange = { c -> onUpdate { it.copy(visualPulseFeedback = c) } },
                        rowClickable = true
                    )
                    GlasmioSwitchPreference(
                        title = { Text("Liquid Glass Refraction", color = glassColors.content) },
                        description = "Real AGSL optical glass shaders via Glasmio",
                        checked = settings.liquidGlassEnabled,
                        onCheckedChange = { c -> onUpdate { it.copy(liquidGlassEnabled = c) } },
                        rowClickable = true
                    )
                    GlasmioSwitchPreference(
                        title = { Text("Reduce Transparency", color = glassColors.content) },
                        description = "Higher contrast & lighter GPU load on Go phones",
                        checked = settings.reduceTransparency,
                        onCheckedChange = { c -> onUpdate { it.copy(reduceTransparency = c) } },
                        rowClickable = true
                    )
                }
            }
        }

        // Reset button & About footer
        item(key = "settings-reset-about") {
            Column {
                GlasmioButton(
                    onClick = { showResetConfirm = true },
                    destructive = true,
                    size = GlasmioButtonSize.Large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SfIcon("arrow.counterclockwise", contentDescription = null, size = 18.dp, tint = AirScrollColors.Coral)
                    Text("Reset Defaults", modifier = Modifier.padding(start = 6.dp))
                }
                GlasmioGroupedTableFooter(
                    text = "AirScroll v${BuildConfig.VERSION_NAME} · UI powered by Glasmio Liquid Glass. 100% private & offline: hand tracking runs locally using MediaPipe Hand Landmarker — no video or images are ever saved or uploaded.",
                    modifier = Modifier.padding(top = 14.dp)
                )
            }
        }
    }

    GlasmioAlertDialog(
        visible = showResetConfirm,
        onDismissRequest = { showResetConfirm = false },
        title = "Reset All Settings?",
        message = "This restores default pinch sensitivity, 125 ms swipe speed, app presets, and Liquid Glass appearance.",
        buttons = listOf(
            GlasmioAlertButtonSpec("Cancel", onClick = { showResetConfirm = false }, role = GlasmioAlertButtonRole.Cancel),
            GlasmioAlertButtonSpec(
                "Reset",
                onClick = {
                    showResetConfirm = false
                    onResetDefaults()
                },
                role = GlasmioAlertButtonRole.Destructive
            )
        )
    )
}

@Composable
private fun SliderWithValue(
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GlasmioSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = valueLabel,
            style = IosTypography.subheadline,
            fontWeight = FontWeight.SemiBold,
            color = AirScrollColors.Cyan,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 56.dp)
        )
    }
}
