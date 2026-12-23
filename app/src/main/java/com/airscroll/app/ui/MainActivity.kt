package com.airscroll.app.ui

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.airscroll.app.AirScrollApplication
import com.airscroll.app.ui.theme.AirScrollTheme

class MainActivity : ComponentActivity() {

    private var autoStartTrigger by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        autoStartTrigger = intent?.getBooleanExtra(EXTRA_AUTO_START, false) == true

        val app = application as AirScrollApplication
        val crashLog = app.readLastCrashLog()
        setContent {
            AirScrollTheme {
                AirScrollApp(
                    settingsRepository = app.settingsRepository,
                    deviceProfile = app.deviceProfile,
                    initialCrashLog = crashLog,
                    onDismissCrashLog = { app.clearLastCrashLog() },
                    autoStartTrigger = autoStartTrigger,
                    onAutoStartHandled = { autoStartTrigger = false }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_AUTO_START, false)) {
            autoStartTrigger = true
        }
    }

    companion object {
        const val EXTRA_AUTO_START = "com.airscroll.app.extra.AUTO_START"
    }
}
