package com.airscroll.app.tracking

import com.airscroll.app.gesture.GestureAction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class TrackingStatus {
    STOPPED,
    ACTIVE,
    PAUSED_MANUAL,
    PAUSED_APP_FILTER,
    PAUSED_TEST_SCREEN,
    ERROR
}

object RuntimeState {
    private val _status = MutableStateFlow(TrackingStatus.STOPPED)
    val status: StateFlow<TrackingStatus> = _status.asStateFlow()

    private val _statusMessage = MutableStateFlow("Ready to start")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val _isAccessibilityConnected = MutableStateFlow(false)
    val isAccessibilityConnected: StateFlow<Boolean> = _isAccessibilityConnected.asStateFlow()

    private val _foregroundPackage = MutableStateFlow<String?>(null)
    val foregroundPackage: StateFlow<String?> = _foregroundPackage.asStateFlow()

    private val _fps = MutableStateFlow(0)
    val fps: StateFlow<Int> = _fps.asStateFlow()

    private val _delegateName = MutableStateFlow("GPU")
    val delegateName: StateFlow<String> = _delegateName.asStateFlow()

    private val _lastGestureAction = MutableStateFlow<GestureAction?>(null)
    val lastGestureAction: StateFlow<GestureAction?> = _lastGestureAction.asStateFlow()

    private val _lastGestureTimestamp = MutableStateFlow(0L)
    val lastGestureTimestamp: StateFlow<Long> = _lastGestureTimestamp.asStateFlow()

    private val _totalGesturesFired = MutableStateFlow(0)
    val totalGesturesFired: StateFlow<Int> = _totalGesturesFired.asStateFlow()

    private val _isServiceRunning = MutableStateFlow(false)
    val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

    private val _isManuallyPaused = MutableStateFlow(false)
    val isManuallyPaused: StateFlow<Boolean> = _isManuallyPaused.asStateFlow()

    private val _isTestScreenOpen = MutableStateFlow(false)
    val isTestScreenOpen: StateFlow<Boolean> = _isTestScreenOpen.asStateFlow()

    fun setServiceRunning(running: Boolean) {
        _isServiceRunning.value = running
        if (!running) {
            _status.value = TrackingStatus.STOPPED
            _statusMessage.value = "Tracking stopped"
            _fps.value = 0
            _isManuallyPaused.value = false
        }
    }

    fun setStatus(status: TrackingStatus, message: String) {
        _status.value = status
        _statusMessage.value = message
    }

    fun setManuallyPaused(paused: Boolean) {
        _isManuallyPaused.value = paused
    }

    fun setTestScreenOpen(open: Boolean) {
        _isTestScreenOpen.value = open
    }

    fun setAccessibilityConnected(connected: Boolean) {
        _isAccessibilityConnected.value = connected
        if (!connected) {
            _foregroundPackage.value = null
        }
    }

    fun setForegroundPackage(pkg: String?) {
        _foregroundPackage.value = pkg
    }

    fun setFps(value: Int) {
        _fps.value = value
    }

    fun setDelegateName(name: String) {
        _delegateName.value = name
    }

    fun recordGestureFired(action: GestureAction, timestampMs: Long) {
        _lastGestureAction.value = action
        _lastGestureTimestamp.value = timestampMs
        _totalGesturesFired.value = _totalGesturesFired.value + 1
    }
}
