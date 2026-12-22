package com.reachcursor;

import android.content.Context;
import android.content.SharedPreferences;

public final class Prefs {

    public static final String PREFS_NAME = "reachcursor_prefs";

    public static final String KEY_LEFT_ENABLED = "left_edge_enabled";
    public static final String KEY_RIGHT_ENABLED = "right_edge_enabled";
    public static final String KEY_EDGE_HINT = "edge_hint_enabled";
    public static final String KEY_BOTTOM_OFFSET_DP = "bottom_offset_dp";
    public static final String KEY_TRIGGER_HEIGHT_DP = "trigger_height_dp";
    public static final String KEY_SPEED_MULTIPLIER = "speed_multiplier";
    public static final String KEY_HOLD_MODE = "hold_mode";
    public static final String KEY_HOLD_DELAY_MS = "hold_delay_ms";
    public static final String KEY_FIXED_LONG_PRESS_MS = "fixed_long_press_ms";
    public static final String KEY_AUTO_HIDE_MS = "auto_hide_ms";
    public static final String KEY_TOP_EDGE_DWELL = "top_edge_dwell_enabled";
    public static final String KEY_TOP_DWELL_DURATION_MS = "top_dwell_duration_ms";

    public static final int HOLD_MODE_AUTO = 0;
    public static final int HOLD_MODE_REALTIME = 1;
    public static final int HOLD_MODE_FIXED = 2;

    public static final int DEFAULT_BOTTOM_OFFSET_DP = 56;
    public static final int DEFAULT_TRIGGER_HEIGHT_DP = 190;
    public static final int MIN_TRIGGER_HEIGHT_DP = 80;
    public static final int MAX_TRIGGER_HEIGHT_DP = 280;
    public static final float DEFAULT_SPEED_MULTIPLIER = 1.9f;
    public static final int DEFAULT_HOLD_DELAY_MS = 220;
    public static final int DEFAULT_FIXED_LONG_PRESS_MS = 650;
    public static final int DEFAULT_AUTO_HIDE_MS = 3500;
    public static final int DEFAULT_TOP_DWELL_DURATION_MS = 450;
    public static final int MIN_TOP_DWELL_DURATION_MS = 150;
    public static final int MAX_TOP_DWELL_DURATION_MS = 1500;

    private final SharedPreferences sp;

    public Prefs(Context context) {
        this.sp = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public void registerListener(SharedPreferences.OnSharedPreferenceChangeListener listener) {
        sp.registerOnSharedPreferenceChangeListener(listener);
    }

    public void unregisterListener(SharedPreferences.OnSharedPreferenceChangeListener listener) {
        sp.unregisterOnSharedPreferenceChangeListener(listener);
    }

    public boolean isLeftEdgeEnabled() {
        return sp.getBoolean(KEY_LEFT_ENABLED, true);
    }

    public void setLeftEdgeEnabled(boolean enabled) {
        sp.edit().putBoolean(KEY_LEFT_ENABLED, enabled).apply();
    }

    public boolean isRightEdgeEnabled() {
        return sp.getBoolean(KEY_RIGHT_ENABLED, true);
    }

    public void setRightEdgeEnabled(boolean enabled) {
        sp.edit().putBoolean(KEY_RIGHT_ENABLED, enabled).apply();
    }

    public boolean isEdgeHintEnabled() {
        return sp.getBoolean(KEY_EDGE_HINT, true);
    }

    public void setEdgeHintEnabled(boolean enabled) {
        sp.edit().putBoolean(KEY_EDGE_HINT, enabled).apply();
    }

    public int getBottomOffsetDp() {
        return CursorMath.clampInt(sp.getInt(KEY_BOTTOM_OFFSET_DP, DEFAULT_BOTTOM_OFFSET_DP), 20, 160);
    }

    public void setBottomOffsetDp(int dp) {
        sp.edit().putInt(KEY_BOTTOM_OFFSET_DP, CursorMath.clampInt(dp, 20, 160)).apply();
    }

    public int getTriggerHeightDp() {
        return CursorMath.clampInt(
                sp.getInt(KEY_TRIGGER_HEIGHT_DP, DEFAULT_TRIGGER_HEIGHT_DP),
                MIN_TRIGGER_HEIGHT_DP,
                MAX_TRIGGER_HEIGHT_DP);
    }

    public void setTriggerHeightDp(int dp) {
        sp.edit().putInt(
                KEY_TRIGGER_HEIGHT_DP,
                CursorMath.clampInt(dp, MIN_TRIGGER_HEIGHT_DP, MAX_TRIGGER_HEIGHT_DP)).apply();
    }

    public float getSpeedMultiplier() {
        return CursorMath.clamp(sp.getFloat(KEY_SPEED_MULTIPLIER, DEFAULT_SPEED_MULTIPLIER), 1.0f, 3.0f);
    }

    public void setSpeedMultiplier(float multiplier) {
        sp.edit().putFloat(KEY_SPEED_MULTIPLIER, CursorMath.clamp(multiplier, 1.0f, 3.0f)).apply();
    }

    public int getHoldMode() {
        return CursorMath.clampInt(sp.getInt(KEY_HOLD_MODE, HOLD_MODE_AUTO), HOLD_MODE_AUTO, HOLD_MODE_FIXED);
    }

    public void setHoldMode(int mode) {
        sp.edit().putInt(KEY_HOLD_MODE, CursorMath.clampInt(mode, HOLD_MODE_AUTO, HOLD_MODE_FIXED)).apply();
    }

    public int getHoldDelayMs() {
        return CursorMath.clampInt(sp.getInt(KEY_HOLD_DELAY_MS, DEFAULT_HOLD_DELAY_MS), 150, 600);
    }

    public void setHoldDelayMs(int ms) {
        sp.edit().putInt(KEY_HOLD_DELAY_MS, CursorMath.clampInt(ms, 150, 600)).apply();
    }

    public int getFixedLongPressMs() {
        return CursorMath.clampInt(
                sp.getInt(KEY_FIXED_LONG_PRESS_MS, DEFAULT_FIXED_LONG_PRESS_MS), 400, 1200);
    }

    public void setFixedLongPressMs(int ms) {
        sp.edit().putInt(KEY_FIXED_LONG_PRESS_MS, CursorMath.clampInt(ms, 400, 1200)).apply();
    }

    public int getAutoHideMs() {
        return CursorMath.clampInt(sp.getInt(KEY_AUTO_HIDE_MS, DEFAULT_AUTO_HIDE_MS), 1000, 8000);
    }

    public void setAutoHideMs(int ms) {
        sp.edit().putInt(KEY_AUTO_HIDE_MS, CursorMath.clampInt(ms, 1000, 8000)).apply();
    }

    public boolean isTopEdgeDwellEnabled() {
        return sp.getBoolean(KEY_TOP_EDGE_DWELL, true);
    }

    public void setTopEdgeDwellEnabled(boolean enabled) {
        sp.edit().putBoolean(KEY_TOP_EDGE_DWELL, enabled).apply();
    }

    public int getTopDwellDurationMs() {
        return CursorMath.clampInt(
                sp.getInt(KEY_TOP_DWELL_DURATION_MS, DEFAULT_TOP_DWELL_DURATION_MS),
                MIN_TOP_DWELL_DURATION_MS,
                MAX_TOP_DWELL_DURATION_MS);
    }

    public void setTopDwellDurationMs(int ms) {
        sp.edit().putInt(
                KEY_TOP_DWELL_DURATION_MS,
                CursorMath.clampInt(ms, MIN_TOP_DWELL_DURATION_MS, MAX_TOP_DWELL_DURATION_MS)).apply();
    }
}
