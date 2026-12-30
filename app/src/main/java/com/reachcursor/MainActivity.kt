package com.reachcursor

import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.reachcursor.ui.ReachCursorApp
import com.reachcursor.ui.theme.ReachCursorTheme

class MainActivity : ComponentActivity() {

    private lateinit var prefs: Prefs
    private var prefsState by mutableStateOf(
        PrefsSnapshot(
            leftEdgeEnabled = true,
            rightEdgeEnabled = true,
            edgeHintEnabled = true,
            bottomOffsetDp = Prefs.DEFAULT_BOTTOM_OFFSET_DP,
            triggerHeightDp = Prefs.DEFAULT_TRIGGER_HEIGHT_DP,
            speedMultiplier = Prefs.DEFAULT_SPEED_MULTIPLIER,
            holdMode = Prefs.HOLD_MODE_AUTO,
            holdDelayMs = Prefs.DEFAULT_HOLD_DELAY_MS,
            fixedLongPressMs = Prefs.DEFAULT_FIXED_LONG_PRESS_MS,
            autoHideMs = Prefs.DEFAULT_AUTO_HIDE_MS,
            topEdgeDwellEnabled = true,
            topDwellDurationMs = Prefs.DEFAULT_TOP_DWELL_DURATION_MS,
        ),
    )
    private var serviceActive by mutableStateOf(false)

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        prefsState = prefs.snapshot()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false

        prefs = Prefs(this)
        prefsState = prefs.snapshot()
        serviceActive = checkServiceActive()

        setContent {
            ReachCursorTheme {
                ReachCursorApp(
                    prefsState = prefsState,
                    serviceActive = serviceActive,
                    onOpenAccessibilitySettings = {
                        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    },
                    onLeftEdgeChange = { prefs.isLeftEdgeEnabled = it },
                    onRightEdgeChange = { prefs.isRightEdgeEnabled = it },
                    onEdgeHintChange = { prefs.isEdgeHintEnabled = it },
                    onTopEdgeDwellChange = { prefs.isTopEdgeDwellEnabled = it },
                    onTriggerHeightChange = { prefs.triggerHeightDp = it },
                    onBottomOffsetChange = { prefs.bottomOffsetDp = it },
                    onSpeedMultiplierChange = { prefs.speedMultiplier = it },
                    onAutoHideMsChange = { prefs.autoHideMs = it },
                    onTopDwellDurationMsChange = { prefs.topDwellDurationMs = it },
                    onHoldModeChange = { prefs.holdMode = it },
                    onHoldDelayMsChange = { prefs.holdDelayMs = it },
                    onFixedLongPressMsChange = { prefs.fixedLongPressMs = it },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        prefs.registerListener(prefListener)
    }

    override fun onResume() {
        super.onResume()
        prefsState = prefs.snapshot()
        serviceActive = checkServiceActive()
    }

    override fun onStop() {
        prefs.unregisterListener(prefListener)
        super.onStop()
    }

    private fun checkServiceActive(): Boolean =
        ReachCursorService.isRunning || isAccessibilityEnabledInSettings()

    private fun isAccessibilityEnabledInSettings(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return false
        return enabled.contains("$packageName/${ReachCursorService::class.java.name}")
    }
}
