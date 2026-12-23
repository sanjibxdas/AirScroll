package com.airscroll.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.airscroll.app.data.AppInfoProvider
import com.airscroll.app.data.GestureSettings
import com.airscroll.app.data.LaunchableAppInfo
import com.airscroll.app.ui.theme.AirScrollColors
import com.kyant.capsule.ContinuousRoundedRectangle
import io.github.neoruaa.glasmio.core.IosCardGroupSpacing
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.preference.GlasmioSwitchPreference
import io.github.neoruaa.glasmio.scaffold.GlasmioContentUnavailableConfiguration
import io.github.neoruaa.glasmio.scaffold.GlasmioContentUnavailableView
import io.github.neoruaa.glasmio.scaffold.GlasmioPinnedListPage
import io.github.neoruaa.glasmio.ui.GlasmioActivityIndicator
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioCardTitle
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import io.github.neoruaa.glasmio.ui.GlasmioMenu
import io.github.neoruaa.glasmio.ui.GlasmioMenuItem
import io.github.neoruaa.glasmio.ui.GlasmioMenuSeparator
import io.github.neoruaa.glasmio.ui.GlasmioSearchBar
import io.github.neoruaa.glasmio.ui.glasmioGroupedListRowBackground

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
    listState: LazyListState,
    bottomPadding: Dp,
    settings: GestureSettings,
    onToggleFilterEnabled: (Boolean) -> Unit,
    onTogglePackage: (String) -> Unit,
    onSelectAllPresets: () -> Unit
) {
    val context = LocalContext.current
    val glassColors = LocalGlassColors.current
    var apps by remember { mutableStateOf<List<LaunchableAppInfo>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf(TextFieldValue("")) }
    var searchActive by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        apps = AppInfoProvider.loadLaunchableApps(context)
        isLoading = false
    }

    val filteredApps = remember(apps, query.text, settings.allowedPackages) {
        val trimmed = query.text.trim().lowercase()
        val matching = if (trimmed.isBlank()) {
            apps
        } else {
            apps.filter {
                it.label.lowercase().contains(trimmed) ||
                    it.packageName.lowercase().contains(trimmed)
            }
        }
        matching.sortedWith(
            compareByDescending<LaunchableAppInfo> { it.packageName in settings.allowedPackages }
                .thenBy { it.label.lowercase() }
        )
    }

    val togglePreset: (List<String>, Boolean) -> Unit = { packages, isSelected ->
        packages.forEach { pkg ->
            if (isSelected && pkg in settings.allowedPackages) {
                onTogglePackage(pkg)
            } else if (!isSelected && pkg == packages.first()) {
                onTogglePackage(pkg)
            }
        }
    }

    GlasmioPinnedListPage(
        title = "App Filter",
        subtitle = "Save battery by tracking only in chosen apps",
        listState = listState,
        bottomPadding = bottomPadding,
        backgroundBrush = AirScrollColors.AmbientGlassBrush,
        verticalArrangement = Arrangement.spacedBy(0.dp),
        actions = {
            GlasmioMenu(
                expanded = menuExpanded,
                onExpandedChange = { menuExpanded = it },
                itemCount = PRESET_APPS.size + 1,
                separatorCount = 1,
                reserveCheckmarkSpace = true,
                anchor = { open ->
                    GlasmioIconButton(onClick = open) {
                        SfIcon("ellipsis", contentDescription = "Filter presets")
                    }
                }
            ) { backdrop, close ->
                GlasmioMenuItem(
                    title = "Reset Presets",
                    onClick = { close(); onSelectAllPresets() },
                    systemName = "arrow.counterclockwise",
                    backdrop = backdrop
                )
                GlasmioMenuSeparator()
                PRESET_APPS.forEach { (name, packages) ->
                    val isSelected = packages.any { it in settings.allowedPackages }
                    GlasmioMenuItem(
                        title = name,
                        onClick = { togglePreset(packages, isSelected) },
                        checked = isSelected,
                        backdrop = backdrop
                    )
                }
            }
        }
    ) {
        // Master filter toggle
        item(key = "apps-master-toggle") {
            GlasmioGroupedList(modifier = Modifier.padding(bottom = IosCardGroupSpacing)) {
                GlasmioSwitchPreference(
                    title = {
                        Text(
                            if (settings.perAppFilterEnabled) "Selected apps only" else "Active in all apps",
                            color = glassColors.content
                        )
                    },
                    description = if (settings.perAppFilterEnabled) {
                        "${settings.allowedPackages.size} apps allowed · Auto-pauses elsewhere"
                    } else {
                        "Gesture tracking runs whenever AirScroll is ON"
                    },
                    icon = {
                        SfIcon("square.grid.2x2.fill", contentDescription = null, tint = AirScrollColors.Cyan)
                    },
                    checked = settings.perAppFilterEnabled,
                    onCheckedChange = onToggleFilterEnabled,
                    rowClickable = true,
                    showTopSeparator = false,
                    switchOnTintColor = AirScrollColors.Cyan
                )
            }
        }

        // Quick preset buttons
        item(key = "apps-presets") {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                contentPadding = PaddingValues(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "preset-reset") {
                    GlasmioButton(
                        onClick = onSelectAllPresets,
                        size = GlasmioButtonSize.Small
                    ) {
                        SfIcon("arrow.counterclockwise", contentDescription = null, size = 13.dp)
                        Text("Reset")
                    }
                }
                items(PRESET_APPS, key = { it.first }) { (name, packages) ->
                    val isSelected = packages.any { it in settings.allowedPackages }
                    GlasmioButton(
                        onClick = { togglePreset(packages, isSelected) },
                        emphasis = if (isSelected) GlassEmphasis.Prominent else GlassEmphasis.Regular,
                        size = GlasmioButtonSize.Small
                    ) {
                        Text(name)
                    }
                }
            }
        }

        // Liquid Glass Search Bar
        item(key = "apps-search") {
            GlasmioSearchBar(
                query = query,
                onQueryChange = { query = it },
                active = searchActive,
                onActiveChange = { searchActive = it },
                onClose = {
                    query = TextFieldValue("")
                    searchActive = false
                },
                placeholder = "Search installed apps…",
                closeContentDescription = "Close search",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            )
        }

        // Apps list header
        item(key = "apps-section-header") {
            GlasmioCardTitle(
                title = if (query.text.isBlank()) "Installed Apps (${filteredApps.size})" else "Results (${filteredApps.size})"
            )
        }

        when {
            isLoading -> {
                item(key = "apps-loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            GlasmioActivityIndicator(color = AirScrollColors.Cyan, size = 30.dp)
                            Text("Loading apps…", color = glassColors.secondaryContent)
                        }
                    }
                }
            }

            filteredApps.isEmpty() -> {
                item(key = "apps-empty") {
                    GlasmioContentUnavailableView(
                        configuration = GlasmioContentUnavailableConfiguration.search(
                            text = "No Matching Apps",
                            secondaryText = "Try searching with a different app name or package ID."
                        ),
                        modifier = Modifier.padding(top = 16.dp)
                    )
                }
            }

            else -> {
                itemsIndexed(
                    items = filteredApps,
                    key = { _, app -> app.packageName }
                ) { index, app ->
                    val checked = app.packageName in settings.allowedPackages
                    val bitmap = remember(app.packageName) {
                        try {
                            app.icon.toBitmap(width = 96, height = 96).asImageBitmap()
                        } catch (_: Throwable) {
                            null
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .glasmioGroupedListRowBackground(
                                first = index == 0,
                                last = index == filteredApps.lastIndex
                            )
                    ) {
                        GlasmioSwitchPreference(
                            title = {
                                Text(
                                    text = app.label,
                                    color = glassColors.content,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            description = app.packageName,
                            icon = {
                                if (bitmap != null) {
                                    Image(
                                        bitmap = bitmap,
                                        contentDescription = app.label,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(ContinuousRoundedRectangle(7.dp))
                                            .background(AirScrollColors.Background)
                                    )
                                } else {
                                    SfIcon(
                                        systemName = "square.grid.2x2.fill",
                                        contentDescription = app.label,
                                        tint = glassColors.secondaryContent
                                    )
                                }
                            },
                            checked = checked,
                            onCheckedChange = { onTogglePackage(app.packageName) },
                            rowClickable = true,
                            showTopSeparator = index > 0,
                            switchOnTintColor = AirScrollColors.Cyan
                        )
                    }
                }
            }
        }
    }
}
