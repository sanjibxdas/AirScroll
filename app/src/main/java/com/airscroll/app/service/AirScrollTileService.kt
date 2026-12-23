package com.airscroll.app.service

import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import com.airscroll.app.tracking.RuntimeState
import com.airscroll.app.ui.MainActivity

/**
 * Quick Settings tile to toggle AirScroll tracking straight from the notification shade.
 * On Android 14/15, camera foreground services may be restricted from starting in the background;
 * if start is rejected, this cleanly launches MainActivity to start tracking in the foreground.
 */
class AirScrollTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        if (RuntimeState.isServiceRunning.value) {
            GestureTrackingService.stop(this)
            qsTile?.apply {
                state = Tile.STATE_INACTIVE
                subtitle = "Off"
                updateTile()
            }
            return
        }

        val hasCamera = ContextCompat.checkSelfPermission(
            this,
            android.Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        val hasA11y = RuntimeState.isAccessibilityConnected.value

        if (!hasCamera || !hasA11y) {
            openMainActivity(autoStart = false)
            return
        }

        try {
            GestureTrackingService.start(this)
            qsTile?.apply {
                state = Tile.STATE_ACTIVE
                subtitle = "Tracking"
                updateTile()
            }
        } catch (_: Throwable) {
            openMainActivity(autoStart = true)
        }
    }

    private fun openMainActivity(autoStart: Boolean) {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_AUTO_START, autoStart)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                200,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val hasCamera = ContextCompat.checkSelfPermission(
            this,
            android.Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        val hasA11y = RuntimeState.isAccessibilityConnected.value
        when {
            RuntimeState.isServiceRunning.value -> {
                tile.state = Tile.STATE_ACTIVE
                tile.subtitle = if (RuntimeState.isManuallyPaused.value) "Paused" else "Active"
            }
            !hasCamera || !hasA11y -> {
                tile.state = Tile.STATE_INACTIVE
                tile.subtitle = "Setup needed"
            }
            else -> {
                tile.state = Tile.STATE_INACTIVE
                tile.subtitle = "Off"
            }
        }
        tile.updateTile()
    }
}
