package com.airscroll.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.airscroll.app.data.AppInfoProvider
import com.airscroll.app.data.GestureSettings
import com.airscroll.app.data.LaunchableAppInfo
import com.airscroll.app.ui.components.NeonCard
import com.airscroll.app.ui.theme.AirScrollColors

private val PRESET_APPS = listOf(
    "Instagram" to listOf("com.instagram.android"),
    "YouTube" to listOf("com.google.android.youtube"),
    "TikTok" to listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"),
    "Reddit" to listOf("com.reddit.frontpage"),
    "Snapchat" to listOf("com.snapchat.android"),
    "X" to listOf("com.twitter.android")
)

@Composable
fun AppsFilterScreen(
    settings: GestureSettings,
    onToggleFilterEnabled: (Boolean) -> Unit,
    onTogglePackage: (String) -> Unit,
    onSelectAllPresets: () -> Unit
) {
    val context = LocalContext.current
    var apps by remember { mutableStateOf<List<LaunchableAppInfo>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        apps = AppInfoProvider.loadLaunchableApps(context)
        isLoading = false
    }

    val filteredApps = remember(apps, query, settings.allowedPackages) {
        val trimmed = query.trim().lowercase()
        val matching = if (trimmed.isBlank()) {
            apps
        } else {
            apps.filter {
                it.label.lowercase().contains(trimmed) ||
                    it.packageName.lowercase().contains(trimmed)
            }
        }
        // Show selected apps first for effortless review
        matching.sortedWith(
            compareByDescending<LaunchableAppInfo> { it.packageName in settings.allowedPackages }
                .thenBy { it.label.lowercase() }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Apps,
                contentDescription = null,
                tint = AirScrollColors.Cyan,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = "App Filter",
                    style = MaterialTheme.typography.headlineSmall,
                    color = AirScrollColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Save battery by tracking only in chosen apps",
                    style = MaterialTheme.typography.bodySmall,
                    color = AirScrollColors.TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        NeonCard(
            borderColor = if (settings.perAppFilterEnabled) AirScrollColors.Cyan.copy(alpha = 0.45f) else AirScrollColors.Border
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (settings.perAppFilterEnabled) "Selected apps only" else "Active in all apps",
                        style = MaterialTheme.typography.titleSmall,
                        color = AirScrollColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (settings.perAppFilterEnabled) {
                            "${settings.allowedPackages.size} apps allowed · Auto-pauses elsewhere"
                        } else {
                            "Gesture tracking runs whenever AirScroll is ON"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = AirScrollColors.TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = settings.perAppFilterEnabled,
                    onCheckedChange = onToggleFilterEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF061018),
                        checkedTrackColor = AirScrollColors.Cyan,
                        uncheckedThumbColor = AirScrollColors.TextSecondary,
                        uncheckedTrackColor = AirScrollColors.SurfaceElevated
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Quick preset chips
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = AirScrollColors.VioletSoft,
                    border = BorderStroke(1.dp, AirScrollColors.Violet.copy(alpha = 0.5f)),
                    onClick = onSelectAllPresets
                ) {
                    Text(
                        text = "Reset Presets",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = AirScrollColors.Violet,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            items(PRESET_APPS) { (name, packages) ->
                val isSelected = packages.any { it in settings.allowedPackages }
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = if (isSelected) AirScrollColors.CyanSoft else AirScrollColors.SurfaceElevated,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) AirScrollColors.Cyan else AirScrollColors.Border
                    ),
                    onClick = {
                        packages.forEach { pkg ->
                            if (isSelected && pkg in settings.allowedPackages) {
                                onTogglePackage(pkg)
                            } else if (!isSelected && pkg == packages.first()) {
                                onTogglePackage(pkg)
                            }
                        }
                    }
                ) {
                    Text(
                        text = name,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) AirScrollColors.Cyan else AirScrollColors.TextSecondary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            placeholder = { Text("Search installed apps…", color = AirScrollColors.TextMuted) },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = AirScrollColors.TextSecondary)
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = AirScrollColors.TextSecondary)
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AirScrollColors.Cyan,
                unfocusedBorderColor = AirScrollColors.Border,
                focusedContainerColor = AirScrollColors.Surface,
                unfocusedContainerColor = AirScrollColors.Surface,
                focusedTextColor = AirScrollColors.TextPrimary,
                unfocusedTextColor = AirScrollColors.TextPrimary
            )
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AirScrollColors.Cyan)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredApps, key = { it.packageName }) { app ->
                    val checked = app.packageName in settings.allowedPackages
                    val bitmap = remember(app.packageName) {
                        try {
                            app.icon.toBitmap(width = 96, height = 96).asImageBitmap()
                        } catch (_: Throwable) {
                            null
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onTogglePackage(app.packageName) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (checked && settings.perAppFilterEnabled) {
                            AirScrollColors.SurfaceElevated
                        } else {
                            AirScrollColors.Surface
                        },
                        border = BorderStroke(
                            1.dp,
                            if (checked && settings.perAppFilterEnabled) {
                                AirScrollColors.Cyan.copy(alpha = 0.45f)
                            } else {
                                AirScrollColors.Border
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (bitmap != null) {
                                Image(
                                    bitmap = bitmap,
                                    contentDescription = app.label,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(AirScrollColors.Background)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(AirScrollColors.Background),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Apps,
                                        contentDescription = app.label,
                                        tint = AirScrollColors.TextMuted,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AirScrollColors.TextPrimary,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = app.packageName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AirScrollColors.TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Switch(
                                checked = checked,
                                onCheckedChange = { onTogglePackage(app.packageName) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFF061018),
                                    checkedTrackColor = AirScrollColors.Cyan,
                                    uncheckedThumbColor = AirScrollColors.TextSecondary,
                                    uncheckedTrackColor = AirScrollColors.Background
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
