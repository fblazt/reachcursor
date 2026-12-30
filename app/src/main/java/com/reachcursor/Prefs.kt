package com.reachcursor

import android.content.Context
import android.content.SharedPreferences

data class PrefsSnapshot(
    val leftEdgeEnabled: Boolean,
    val rightEdgeEnabled: Boolean,
    val edgeHintEnabled: Boolean,
    val bottomOffsetDp: Int,
    val triggerHeightDp: Int,
    val speedMultiplier: Float,
    val holdMode: Int,
    val holdDelayMs: Int,
    val fixedLongPressMs: Int,
    val autoHideMs: Int,
    val topEdgeDwellEnabled: Boolean,
    val topDwellDurationMs: Int,
)

class Prefs(context: Context) {

    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        sp.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        sp.unregisterOnSharedPreferenceChangeListener(listener)
    }

    var isLeftEdgeEnabled: Boolean
        get() = sp.getBoolean(KEY_LEFT_ENABLED, true)
        set(value) = sp.edit().putBoolean(KEY_LEFT_ENABLED, value).apply()

    var isRightEdgeEnabled: Boolean
        get() = sp.getBoolean(KEY_RIGHT_ENABLED, true)
        set(value) = sp.edit().putBoolean(KEY_RIGHT_ENABLED, value).apply()

    var isEdgeHintEnabled: Boolean
        get() = sp.getBoolean(KEY_EDGE_HINT, true)
        set(value) = sp.edit().putBoolean(KEY_EDGE_HINT, value).apply()

    var bottomOffsetDp: Int
        get() = CursorMath.clampInt(sp.getInt(KEY_BOTTOM_OFFSET_DP, DEFAULT_BOTTOM_OFFSET_DP), MIN_BOTTOM_OFFSET_DP, MAX_BOTTOM_OFFSET_DP)
        set(value) = sp.edit().putInt(KEY_BOTTOM_OFFSET_DP, CursorMath.clampInt(value, MIN_BOTTOM_OFFSET_DP, MAX_BOTTOM_OFFSET_DP)).apply()

    var triggerHeightDp: Int
        get() = CursorMath.clampInt(sp.getInt(KEY_TRIGGER_HEIGHT_DP, DEFAULT_TRIGGER_HEIGHT_DP), MIN_TRIGGER_HEIGHT_DP, MAX_TRIGGER_HEIGHT_DP)
        set(value) = sp.edit().putInt(KEY_TRIGGER_HEIGHT_DP, CursorMath.clampInt(value, MIN_TRIGGER_HEIGHT_DP, MAX_TRIGGER_HEIGHT_DP)).apply()

    var speedMultiplier: Float
        get() = CursorMath.clamp(sp.getFloat(KEY_SPEED_MULTIPLIER, DEFAULT_SPEED_MULTIPLIER), MIN_SPEED_MULTIPLIER, MAX_SPEED_MULTIPLIER)
        set(value) = sp.edit().putFloat(KEY_SPEED_MULTIPLIER, CursorMath.clamp(value, MIN_SPEED_MULTIPLIER, MAX_SPEED_MULTIPLIER)).apply()

    var holdMode: Int
        get() = CursorMath.clampInt(sp.getInt(KEY_HOLD_MODE, HOLD_MODE_AUTO), HOLD_MODE_AUTO, HOLD_MODE_FIXED)
        set(value) = sp.edit().putInt(KEY_HOLD_MODE, CursorMath.clampInt(value, HOLD_MODE_AUTO, HOLD_MODE_FIXED)).apply()

    var holdDelayMs: Int
        get() = CursorMath.clampInt(sp.getInt(KEY_HOLD_DELAY_MS, DEFAULT_HOLD_DELAY_MS), MIN_HOLD_DELAY_MS, MAX_HOLD_DELAY_MS)
        set(value) = sp.edit().putInt(KEY_HOLD_DELAY_MS, CursorMath.clampInt(value, MIN_HOLD_DELAY_MS, MAX_HOLD_DELAY_MS)).apply()

    var fixedLongPressMs: Int
        get() = CursorMath.clampInt(sp.getInt(KEY_FIXED_LONG_PRESS_MS, DEFAULT_FIXED_LONG_PRESS_MS), MIN_FIXED_LONG_PRESS_MS, MAX_FIXED_LONG_PRESS_MS)
        set(value) = sp.edit().putInt(KEY_FIXED_LONG_PRESS_MS, CursorMath.clampInt(value, MIN_FIXED_LONG_PRESS_MS, MAX_FIXED_LONG_PRESS_MS)).apply()

    var autoHideMs: Int
        get() = CursorMath.clampInt(sp.getInt(KEY_AUTO_HIDE_MS, DEFAULT_AUTO_HIDE_MS), MIN_AUTO_HIDE_MS, MAX_AUTO_HIDE_MS)
        set(value) = sp.edit().putInt(KEY_AUTO_HIDE_MS, CursorMath.clampInt(value, MIN_AUTO_HIDE_MS, MAX_AUTO_HIDE_MS)).apply()

    var isTopEdgeDwellEnabled: Boolean
        get() = sp.getBoolean(KEY_TOP_EDGE_DWELL, true)
        set(value) = sp.edit().putBoolean(KEY_TOP_EDGE_DWELL, value).apply()

    var topDwellDurationMs: Int
        get() = CursorMath.clampInt(sp.getInt(KEY_TOP_DWELL_DURATION_MS, DEFAULT_TOP_DWELL_DURATION_MS), MIN_TOP_DWELL_DURATION_MS, MAX_TOP_DWELL_DURATION_MS)
        set(value) = sp.edit().putInt(KEY_TOP_DWELL_DURATION_MS, CursorMath.clampInt(value, MIN_TOP_DWELL_DURATION_MS, MAX_TOP_DWELL_DURATION_MS)).apply()

    fun snapshot(): PrefsSnapshot = PrefsSnapshot(
        leftEdgeEnabled = isLeftEdgeEnabled,
        rightEdgeEnabled = isRightEdgeEnabled,
        edgeHintEnabled = isEdgeHintEnabled,
        bottomOffsetDp = bottomOffsetDp,
        triggerHeightDp = triggerHeightDp,
        speedMultiplier = speedMultiplier,
        holdMode = holdMode,
        holdDelayMs = holdDelayMs,
        fixedLongPressMs = fixedLongPressMs,
        autoHideMs = autoHideMs,
        topEdgeDwellEnabled = isTopEdgeDwellEnabled,
        topDwellDurationMs = topDwellDurationMs,
    )

    companion object {
        const val PREFS_NAME = "reachcursor_prefs"

        const val KEY_LEFT_ENABLED = "left_edge_enabled"
        const val KEY_RIGHT_ENABLED = "right_edge_enabled"
        const val KEY_EDGE_HINT = "edge_hint_enabled"
        const val KEY_BOTTOM_OFFSET_DP = "bottom_offset_dp"
        const val KEY_TRIGGER_HEIGHT_DP = "trigger_height_dp"
        const val KEY_SPEED_MULTIPLIER = "speed_multiplier"
        const val KEY_HOLD_MODE = "hold_mode"
        const val KEY_HOLD_DELAY_MS = "hold_delay_ms"
        const val KEY_FIXED_LONG_PRESS_MS = "fixed_long_press_ms"
        const val KEY_AUTO_HIDE_MS = "auto_hide_ms"
        const val KEY_TOP_EDGE_DWELL = "top_edge_dwell_enabled"
        const val KEY_TOP_DWELL_DURATION_MS = "top_dwell_duration_ms"

        const val HOLD_MODE_AUTO = 0
        const val HOLD_MODE_REALTIME = 1
        const val HOLD_MODE_FIXED = 2

        const val DEFAULT_BOTTOM_OFFSET_DP = 56
        const val MIN_BOTTOM_OFFSET_DP = 20
        const val MAX_BOTTOM_OFFSET_DP = 160

        const val DEFAULT_TRIGGER_HEIGHT_DP = 190
        const val MIN_TRIGGER_HEIGHT_DP = 80
        const val MAX_TRIGGER_HEIGHT_DP = 280

        const val DEFAULT_SPEED_MULTIPLIER = 1.9f
        const val MIN_SPEED_MULTIPLIER = 1.0f
        const val MAX_SPEED_MULTIPLIER = 3.0f

        const val DEFAULT_HOLD_DELAY_MS = 220
        const val MIN_HOLD_DELAY_MS = 150
        const val MAX_HOLD_DELAY_MS = 600

        const val DEFAULT_FIXED_LONG_PRESS_MS = 650
        const val MIN_FIXED_LONG_PRESS_MS = 400
        const val MAX_FIXED_LONG_PRESS_MS = 1200

        const val DEFAULT_AUTO_HIDE_MS = 3500
        const val MIN_AUTO_HIDE_MS = 1000
        const val MAX_AUTO_HIDE_MS = 8000

        const val DEFAULT_TOP_DWELL_DURATION_MS = 450
        const val MIN_TOP_DWELL_DURATION_MS = 150
        const val MAX_TOP_DWELL_DURATION_MS = 1500
    }
}
